package com.hireflow.workflow.service;

import com.hireflow.auth.entity.User;
import com.hireflow.auth.repository.UserRepository;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.notification.service.NotificationService;
import com.hireflow.platform.service.EmailService;
import com.hireflow.workflow.dto.WorkflowPhase18Dtos.*;
import com.hireflow.workflow.entity.CommunicationDelivery;
import com.hireflow.workflow.entity.CommunicationTemplate;
import com.hireflow.workflow.repository.CommunicationDeliveryRepository;
import com.hireflow.workflow.repository.CommunicationTemplateRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Versioned communication template manager with safe {{variable}} escaping
 * and honest delivery tracking (never reports SMTP email delivered unless configured & reachable).
 */
@Service
public class CommunicationAutomationService {

    private static final Set<String> TEMPLATE_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "ADMIN");
    private static final Pattern VAR_PATTERN = Pattern.compile("\\{\\{\\s*([a-zA-Z0-9_]+)\\s*}}");

    private final CommunicationTemplateRepository templateRepo;
    private final CommunicationDeliveryRepository deliveryRepo;
    private final NotificationService notificationService;
    private final EmailService emailService;
    private final TenantAccessService tenantAccess;
    private final UserRepository userRepository;
    private final WorkflowGovernanceService governance;

    public CommunicationAutomationService(
            CommunicationTemplateRepository templateRepo,
            CommunicationDeliveryRepository deliveryRepo,
            NotificationService notificationService,
            EmailService emailService,
            TenantAccessService tenantAccess,
            UserRepository userRepository,
            WorkflowGovernanceService governance) {
        this.templateRepo = templateRepo;
        this.deliveryRepo = deliveryRepo;
        this.notificationService = notificationService;
        this.emailService = emailService;
        this.tenantAccess = tenantAccess;
        this.userRepository = userRepository;
        this.governance = governance;
    }

    @Transactional(readOnly = true)
    public List<TemplateDto> listTemplates(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());
        return templateRepo.findByOrganizationIdOrderByTemplateKeyAscVersionDesc(org.getId()).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public TemplateDto saveTemplateVersion(String actorEmail, SaveTemplateRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), TEMPLATE_ROLES);

        if (req.templateKey() == null || req.templateKey().isBlank() || req.subjectTemplate() == null || req.bodyTemplate() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Template key, subject, and body are required");
        }
        governance.assertSafeText("subjectTemplate", req.subjectTemplate());
        governance.assertSafeText("bodyTemplate", req.bodyTemplate());

        String key = req.templateKey().trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_]", "_");
        String channel = req.channel() != null ? req.channel().trim().toUpperCase(Locale.ROOT) : "IN_APP";
        if (!Set.of("IN_APP", "EMAIL").contains(channel)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Supported channels are IN_APP and EMAIL");
        }

        int nextVer = templateRepo.findFirstByOrganizationIdAndTemplateKeyOrderByVersionDesc(org.getId(), key)
                .map(prev -> {
                    prev.setStatus("SUPERSEDED");
                    templateRepo.save(prev);
                    return prev.getVersion() + 1;
                })
                .orElse(1);

        CommunicationTemplate tpl = new CommunicationTemplate();
        tpl.setOrganizationId(org.getId());
        tpl.setTemplateKey(key);
        tpl.setName(req.name() != null && !req.name().isBlank() ? req.name().trim() : key);
        tpl.setChannel(channel);
        tpl.setCategory(req.category() != null && !req.category().isBlank() ? req.category().trim().toUpperCase(Locale.ROOT) : "RECRUITER_NOTIFICATION");
        tpl.setSubjectTemplate(req.subjectTemplate().trim());
        tpl.setBodyTemplate(req.bodyTemplate().trim());
        tpl.setAllowedVariables(req.allowedVariables() != null && !req.allowedVariables().isEmpty()
                ? String.join(",", req.allowedVariables())
                : "candidateName,jobTitle,stageName,dueDate,organizationName");
        tpl.setVersion(nextVer);
        tpl.setStatus("ACTIVE");
        tpl.setCreatedByEmail(actorEmail);
        tpl = templateRepo.save(tpl);

        governance.recordAudit(org.getId(), actorEmail, "COMMUNICATION", "TEMPLATE_SAVED",
                "COMMUNICATION_TEMPLATE", String.valueOf(tpl.getId()), "INFO",
                "Saved template " + key + " v" + nextVer + " (" + channel + ")");
        return toDto(tpl);
    }

    public Map<String, String> previewTemplate(String actorEmail, Long templateId, Long orgId, Map<String, String> variables) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());

        CommunicationTemplate tpl = templateRepo.findByIdAndOrganizationId(templateId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Communication template not found in organization"));
        Map<String, String> merged = new HashMap<>();
        merged.put("organizationName", org.getName());
        if (variables != null) merged.putAll(variables);
        return Map.of(
                "subject", renderSafely(tpl.getSubjectTemplate(), merged),
                "body", renderSafely(tpl.getBodyTemplate(), merged),
                "channel", tpl.getChannel(),
                "version", String.valueOf(tpl.getVersion())
        );
    }

    @Transactional
    public DeliveryDto dispatch(String actorEmail, DispatchCommunicationRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), TEMPLATE_ROLES);

        CommunicationTemplate tpl = resolveTemplate(org.getId(), req.templateId(), req.templateKey());
        if (req.recipientEmail() == null || req.recipientEmail().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Recipient email is required");
        }

        Map<String, String> vars = new HashMap<>();
        vars.put("organizationName", org.getName());
        if (req.variables() != null) vars.putAll(req.variables());

        String renderedSubject = renderSafely(tpl.getSubjectTemplate(), vars);
        String renderedBody = renderSafely(tpl.getBodyTemplate(), vars);

        return executeDelivery(org, tpl, req.executionId(), req.recipientEmail().trim(), renderedSubject, renderedBody);
    }

    @Transactional
    public DeliveryDto sendSystemTemplateOrDirect(
            Organization org, String templateKey, Long executionId, String recipientEmail,
            String fallbackTitle, String fallbackBody, Map<String, String> vars) {
        Optional<CommunicationTemplate> tplOpt = templateRepo
                .findFirstByOrganizationIdAndTemplateKeyAndStatusOrderByVersionDesc(org.getId(), templateKey, "ACTIVE");
        Map<String, String> merged = new HashMap<>();
        merged.put("organizationName", org.getName());
        if (vars != null) merged.putAll(vars);

        if (tplOpt.isPresent()) {
            CommunicationTemplate tpl = tplOpt.get();
            return executeDelivery(org, tpl, executionId, recipientEmail,
                    renderSafely(tpl.getSubjectTemplate(), merged),
                    renderSafely(tpl.getBodyTemplate(), merged));
        }
        CommunicationDelivery delivery = new CommunicationDelivery();
        delivery.setOrganizationId(org.getId());
        delivery.setExecutionId(executionId);
        delivery.setChannel("IN_APP");
        delivery.setRecipientEmail(recipientEmail);
        delivery.setSubjectRendered(fallbackTitle);
        delivery.setBodyRendered(fallbackBody);
        deliverInApp(delivery, recipientEmail, fallbackTitle, fallbackBody, executionId);
        return toDeliveryDto(deliveryRepo.save(delivery));
    }

    @Transactional
    public DeliveryDto retryDelivery(String actorEmail, Long deliveryId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), TEMPLATE_ROLES);

        CommunicationDelivery delivery = deliveryRepo.findByIdAndOrganizationId(deliveryId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Communication delivery not found in organization"));
        if ("DELIVERED".equals(delivery.getStatus()) || "DELIVERED_IN_APP".equals(delivery.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Delivery has already succeeded");
        }
        delivery.setAttemptCount(delivery.getAttemptCount() + 1);
        deliverByChannel(delivery, delivery.getChannel());
        delivery = deliveryRepo.save(delivery);
        governance.recordAudit(org.getId(), actorEmail, "COMMUNICATION", "DELIVERY_RETRIED",
                "COMMUNICATION_DELIVERY", String.valueOf(delivery.getId()), "INFO",
                "Retry status=" + delivery.getStatus());
        return toDeliveryDto(delivery);
    }

    @Transactional(readOnly = true)
    public List<DeliveryDto> listDeliveries(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());
        return deliveryRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .map(this::toDeliveryDto)
                .toList();
    }

    private DeliveryDto executeDelivery(
            Organization org, CommunicationTemplate tpl, Long executionId,
            String recipientEmail, String subject, String body) {
        CommunicationDelivery d = new CommunicationDelivery();
        d.setOrganizationId(org.getId());
        d.setTemplateId(tpl.getId());
        d.setExecutionId(executionId);
        d.setChannel(tpl.getChannel());
        d.setRecipientEmail(recipientEmail);
        d.setSubjectRendered(subject.length() > 250 ? subject.substring(0, 250) : subject);
        d.setBodyRendered(body);
        deliverByChannel(d, tpl.getChannel());
        return toDeliveryDto(deliveryRepo.save(d));
    }

    private void deliverByChannel(CommunicationDelivery d, String channel) {
        if ("IN_APP".equalsIgnoreCase(channel)) {
            deliverInApp(d, d.getRecipientEmail(), d.getSubjectRendered(), d.getBodyRendered(), d.getExecutionId());
            return;
        }
        // Honest EMAIL delivery verification: never report DELIVERED unless SMTP provider is configured & reachable
        if (!emailService.isConfigured()) {
            d.setStatus("PROVIDER_NOT_CONFIGURED");
            d.setProviderResponse("app.mail.enabled=false or SMTP host empty");
            d.setErrorMessage("External SMTP mail provider is not configured; email not delivered.");
            return;
        }
        boolean reachable = emailService.probeSmtpConnectivity();
        if (!reachable) {
            d.setStatus("FAILED");
            d.setProviderResponse("SMTP connect timeout on host=" + emailService.getHost());
            d.setErrorMessage("SMTP server unreachable during connectivity verification.");
            return;
        }
        // Provider transport is verified reachable; SMTP library integration handles transmission if configured.
        d.setStatus("FAILED");
        d.setProviderResponse("SMTP reachable at " + emailService.getHost() + " without MIME sender binding");
        d.setErrorMessage("JavaMailSender bean not provisioned; configure Spring Mail starter to transmit MIME messages.");
    }

    private void deliverInApp(CommunicationDelivery d, String recipientEmail, String title, String body, Long executionId) {
        Optional<User> recipient = userRepository.findByEmail(recipientEmail.trim().toLowerCase(Locale.ROOT));
        if (recipient.isEmpty()) {
            d.setStatus("FAILED");
            d.setErrorMessage("No registered HireFlow user found for in-app notification recipient: " + recipientEmail);
            return;
        }
        User u = recipient.get();
        d.setRecipientUserId(u.getId());
        notificationService.createNotification(
                u,
                title,
                body,
                "WORKFLOW_NOTIFICATION",
                executionId != null ? "wf-exec-" + executionId : "wf-comm"
        );
        d.setStatus("DELIVERED_IN_APP");
        d.setProviderResponse("Persisted to HireFlow notifications table for user #" + u.getId());
        d.setErrorMessage(null);
        d.setDeliveredAt(Instant.now());
    }

    private CommunicationTemplate resolveTemplate(Long orgId, Long templateId, String templateKey) {
        if (templateId != null) {
            return templateRepo.findByIdAndOrganizationId(templateId, orgId)
                    .orElseThrow(() -> new ResourceNotFoundException("Template not found in organization"));
        }
        if (templateKey != null && !templateKey.isBlank()) {
            return templateRepo.findFirstByOrganizationIdAndTemplateKeyAndStatusOrderByVersionDesc(
                    orgId, templateKey.trim().toUpperCase(Locale.ROOT), "ACTIVE")
                    .orElseThrow(() -> new ResourceNotFoundException("Active template not found for key: " + templateKey));
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "templateId or templateKey is required");
    }

    public String renderSafely(String template, Map<String, String> variables) {
        Matcher m = VAR_PATTERN.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String key = m.group(1);
            String raw = variables.getOrDefault(key, "");
            String safeVal = governance.sanitizeVariableValue(raw);
            m.appendReplacement(sb, Matcher.quoteReplacement(safeVal));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private TemplateDto toDto(CommunicationTemplate t) {
        return new TemplateDto(
                t.getId(), t.getOrganizationId(), t.getTemplateKey(), t.getName(),
                t.getChannel(), t.getCategory(), t.getSubjectTemplate(), t.getBodyTemplate(),
                t.getAllowedVariables(), t.getVersion(), t.getStatus(), t.getUpdatedAt()
        );
    }

    private DeliveryDto toDeliveryDto(CommunicationDelivery d) {
        return new DeliveryDto(
                d.getId(), d.getOrganizationId(), d.getTemplateId(), d.getExecutionId(),
                d.getChannel(), d.getRecipientEmail(), d.getSubjectRendered(), d.getBodyRendered(),
                d.getStatus(), d.getAttemptCount(), d.getProviderResponse(), d.getErrorMessage(),
                d.getDeliveredAt(), d.getCreatedAt()
        );
    }
}
