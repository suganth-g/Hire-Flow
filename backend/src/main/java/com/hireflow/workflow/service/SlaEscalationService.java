package com.hireflow.workflow.service;

import com.hireflow.auth.entity.User;
import com.hireflow.auth.repository.UserRepository;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.repository.OrganizationRepository;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.notification.service.NotificationService;
import com.hireflow.workflow.dto.WorkflowPhase18Dtos.*;
import com.hireflow.workflow.entity.*;
import com.hireflow.workflow.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
public class SlaEscalationService {

    private static final Set<String> SLA_ADMIN_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "ADMIN");
    private static final Set<String> TARGET_TYPES = Set.of(
            "STAGE_SLA", "INTERVIEW_FEEDBACK", "APPROVAL_SLA", "ASSESSMENT_EVALUATION"
    );

    private final EscalationPolicyRepository policyRepo;
    private final EscalationHistoryRepository historyRepo;
    private final WorkflowExecutionStepRepository stepRepo;
    private final ApprovalRequestRepository approvalRepo;
    private final InterviewAssessmentAssignmentRepository assignmentRepo;
    private final OrganizationRepository orgRepo;
    private final UserRepository userRepo;
    private final TenantAccessService tenantAccess;
    private final NotificationService notificationService;
    private final WorkflowGovernanceService governance;

    public SlaEscalationService(
            EscalationPolicyRepository policyRepo,
            EscalationHistoryRepository historyRepo,
            WorkflowExecutionStepRepository stepRepo,
            ApprovalRequestRepository approvalRepo,
            InterviewAssessmentAssignmentRepository assignmentRepo,
            OrganizationRepository orgRepo,
            UserRepository userRepo,
            TenantAccessService tenantAccess,
            NotificationService notificationService,
            WorkflowGovernanceService governance) {
        this.policyRepo = policyRepo;
        this.historyRepo = historyRepo;
        this.stepRepo = stepRepo;
        this.approvalRepo = approvalRepo;
        this.assignmentRepo = assignmentRepo;
        this.orgRepo = orgRepo;
        this.userRepo = userRepo;
        this.tenantAccess = tenantAccess;
        this.notificationService = notificationService;
        this.governance = governance;
    }

    @Transactional(readOnly = true)
    public List<EscalationPolicyDto> listPolicies(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());
        return policyRepo.findByOrganizationIdOrderByTargetTypeAscCreatedAtDesc(org.getId()).stream()
                .map(this::toPolicyDto)
                .toList();
    }

    @Transactional
    public EscalationPolicyDto createPolicy(String actorEmail, CreateEscalationPolicyRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), SLA_ADMIN_ROLES);

        if (req.name() == null || req.name().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Escalation policy name is required");
        }
        String targetType = req.targetType() != null ? req.targetType().trim().toUpperCase(Locale.ROOT) : "STAGE_SLA";
        if (!TARGET_TYPES.contains(targetType)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid SLA targetType: " + targetType);
        }

        EscalationPolicy ep = new EscalationPolicy();
        ep.setOrganizationId(org.getId());
        ep.setName(req.name().trim());
        ep.setTargetType(targetType);
        ep.setSlaHours(req.slaHours() != null ? Math.max(1, req.slaHours()) : 48);
        ep.setReminderIntervalHours(req.reminderIntervalHours() != null ? Math.max(1, req.reminderIntervalHours()) : 12);
        ep.setEscalateToRole(req.escalateToRole() != null && !req.escalateToRole().isBlank()
                ? req.escalateToRole().trim().toUpperCase(Locale.ROOT) : "ORG_ADMIN");
        ep.setEscalateToEmail(req.escalateToEmail() != null && !req.escalateToEmail().isBlank()
                ? req.escalateToEmail().trim() : actorEmail);
        ep.setNotifyChannels(req.notifyChannels() != null && !req.notifyChannels().isBlank()
                ? req.notifyChannels().trim().toUpperCase(Locale.ROOT) : "IN_APP");
        ep.setEnabled(req.enabled() == null || Boolean.TRUE.equals(req.enabled()));
        ep.setCreatedByEmail(actorEmail);
        ep = policyRepo.save(ep);

        governance.recordAudit(org.getId(), actorEmail, "SLA", "ESCALATION_POLICY_CREATED",
                "ESCALATION_POLICY", String.valueOf(ep.getId()), "INFO",
                "Created SLA policy '" + ep.getName() + "' (" + targetType + ", " + ep.getSlaHours() + "h)");
        return toPolicyDto(ep);
    }

    @Transactional(readOnly = true)
    public List<EscalationHistoryDto> listHistory(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());
        return historyRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .map(this::toHistoryDto)
                .toList();
    }

    @Transactional
    public List<EscalationHistoryDto> evaluateOverdueSlas(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), SLA_ADMIN_ROLES);
        return sweepOrganizationSlas(org, actorEmail);
    }

    @Transactional
    public EscalationHistoryDto resolveEscalation(String actorEmail, Long escalationId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), SLA_ADMIN_ROLES);

        EscalationHistory eh = historyRepo.findByIdAndOrganizationId(escalationId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Escalation record not found in organization"));
        eh.setStatus("RESOLVED");
        eh.setResolvedAt(Instant.now());
        eh = historyRepo.save(eh);
        governance.recordAudit(org.getId(), actorEmail, "SLA", "ESCALATION_RESOLVED",
                "ESCALATION_HISTORY", String.valueOf(eh.getId()), "INFO", "Resolved escalation for " + eh.getTargetLabel());
        return toHistoryDto(eh);
    }

    @Scheduled(fixedDelay = 300000)
    @Transactional
    public void scheduledSlaSweep() {
        for (Organization org : orgRepo.findAll()) {
            if ("ACTIVE".equalsIgnoreCase(org.getStatus())) {
                sweepOrganizationSlas(org, "system@hireflow.local");
            }
        }
    }

    private List<EscalationHistoryDto> sweepOrganizationSlas(Organization org, String actorEmail) {
        Instant now = Instant.now();
        List<EscalationHistoryDto> newlyEscalated = new ArrayList<>();

        Map<String, EscalationPolicy> policyByType = new HashMap<>();
        for (EscalationPolicy p : policyRepo.findByOrganizationIdOrderByTargetTypeAscCreatedAtDesc(org.getId())) {
            if (p.isEnabled()) {
                policyByType.putIfAbsent(p.getTargetType(), p);
            }
        }

        // 1. Overdue Workflow Execution Steps
        List<WorkflowExecutionStep> overdueSteps = stepRepo.findByOrganizationIdAndStatusInAndDueAtBefore(
                org.getId(), List.of("PENDING", "RUNNING", "WAITING_APPROVAL", "WAITING_MANUAL_DECISION"), now);
        EscalationPolicy stagePolicy = policyByType.get("STAGE_SLA");
        for (WorkflowExecutionStep st : overdueSteps) {
            EscalationHistoryDto created = createIdempotentEscalation(
                    org, stagePolicy, st.getExecutionId(), "STAGE_SLA", "step-" + st.getId(),
                    "Workflow Stage: " + st.getNodeLabel(), st.getDueAt(), now, actorEmail);
            if (created != null) newlyEscalated.add(created);
        }

        // 2. Overdue Approval Requests
        List<ApprovalRequest> overdueApprovals = approvalRepo.findByOrganizationIdAndStatusInAndDueAtBefore(
                org.getId(), List.of("PENDING", "IN_REVIEW"), now);
        EscalationPolicy approvalPolicy = policyByType.get("APPROVAL_SLA");
        for (ApprovalRequest ar : overdueApprovals) {
            ar.setStatus("ESCALATED");
            ar.setEscalatedAt(now);
            approvalRepo.save(ar);
            EscalationHistoryDto created = createIdempotentEscalation(
                    org, approvalPolicy, ar.getExecutionId(), "APPROVAL_SLA", "approval-" + ar.getId(),
                    "Approval: " + ar.getTitle(), ar.getDueAt(), now, actorEmail);
            if (created != null) newlyEscalated.add(created);
        }

        // 3. Overdue Interview Feedback & Assessment Evaluations
        List<InterviewAssessmentAssignment> overdueOps = assignmentRepo.findByOrganizationIdAndStatusInAndDueAtBefore(
                org.getId(), List.of("ASSIGNED", "SCHEDULED", "IN_PROGRESS", "FEEDBACK_PENDING", "OVERDUE"), now);
        for (InterviewAssessmentAssignment op : overdueOps) {
            if (op.isFeedbackSubmitted()) continue;
            String targetType = "CODING_ASSESSMENT".equals(op.getAssignmentType()) ? "ASSESSMENT_EVALUATION" : "INTERVIEW_FEEDBACK";
            op.setStatus("OVERDUE");
            op.setEscalated(true);
            assignmentRepo.save(op);
            EscalationHistoryDto created = createIdempotentEscalation(
                    org, policyByType.get(targetType), op.getExecutionId(), targetType, "assignment-" + op.getId(),
                    op.getAssignmentType() + " for " + op.getCandidateEmail(), op.getDueAt(), now, actorEmail);
            if (created != null) newlyEscalated.add(created);
        }

        return newlyEscalated;
    }

    private EscalationHistoryDto createIdempotentEscalation(
            Organization org, EscalationPolicy policy, Long executionId,
            String targetType, String targetId, String label,
            Instant dueAt, Instant now, String actorEmail) {
        if (historyRepo.existsByOrganizationIdAndTargetTypeAndTargetIdAndStatusIn(
                org.getId(), targetType, targetId, List.of("OPEN", "NOTIFIED"))) {
            return null;
        }
        String recipient = policy != null && policy.getEscalateToEmail() != null && !policy.getEscalateToEmail().isBlank()
                ? policy.getEscalateToEmail()
                : actorEmail;
        long overdueMinutes = dueAt != null ? Math.max(1, Duration.between(dueAt, now).toMinutes()) : 1;

        EscalationHistory eh = new EscalationHistory();
        eh.setOrganizationId(org.getId());
        eh.setPolicyId(policy != null ? policy.getId() : null);
        eh.setExecutionId(executionId);
        eh.setTargetType(targetType);
        eh.setTargetId(targetId);
        eh.setTargetLabel(label);
        eh.setDueAt(dueAt);
        eh.setOverdueMinutes(overdueMinutes);
        eh.setEscalatedToEmail(recipient);
        eh.setActionTaken("In-app SLA escalation notification dispatched to " + recipient);
        eh.setStatus("NOTIFIED");
        eh = historyRepo.save(eh);

        userRepo.findByEmail(recipient.trim().toLowerCase(Locale.ROOT)).ifPresent(u ->
                notificationService.createNotification(u,
                        "SLA Escalation: " + label,
                        targetType + " overdue by " + overdueMinutes + " minute(s).",
                        "SLA_ESCALATION", targetId));

        governance.recordAudit(org.getId(), actorEmail, "SLA", "SLA_ESCALATED", targetType, targetId, "WARN",
                "Escalated overdue item '" + label + "' (" + overdueMinutes + "m overdue) to " + recipient);
        return toHistoryDto(eh);
    }

    private EscalationPolicyDto toPolicyDto(EscalationPolicy ep) {
        return new EscalationPolicyDto(
                ep.getId(), ep.getOrganizationId(), ep.getName(), ep.getTargetType(),
                ep.getSlaHours(), ep.getReminderIntervalHours(), ep.getEscalateToRole(),
                ep.getEscalateToEmail(), ep.getNotifyChannels(), ep.isEnabled(), ep.getUpdatedAt()
        );
    }

    private EscalationHistoryDto toHistoryDto(EscalationHistory eh) {
        return new EscalationHistoryDto(
                eh.getId(), eh.getOrganizationId(), eh.getPolicyId(), eh.getExecutionId(),
                eh.getTargetType(), eh.getTargetId(), eh.getTargetLabel(),
                eh.getDueAt(), eh.getOverdueMinutes(), eh.getEscalatedToEmail(),
                eh.getActionTaken(), eh.getStatus(), eh.getResolvedAt(), eh.getCreatedAt()
        );
    }
}
