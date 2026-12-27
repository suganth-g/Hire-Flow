package com.hireflow.workflow.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireflow.auth.entity.Role;
import com.hireflow.auth.entity.User;
import com.hireflow.auth.repository.UserRepository;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.entity.OrganizationMembership;
import com.hireflow.enterprise.repository.OrganizationMembershipRepository;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.workflow.dto.WorkflowPhase18Dtos.*;
import com.hireflow.workflow.entity.ApprovalDecision;
import com.hireflow.workflow.entity.ApprovalRequest;
import com.hireflow.workflow.entity.ApprovalWorkflow;
import com.hireflow.workflow.event.ApprovalCompletedEvent;
import com.hireflow.workflow.repository.ApprovalDecisionRepository;
import com.hireflow.workflow.repository.ApprovalRequestRepository;
import com.hireflow.workflow.repository.ApprovalWorkflowRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class ApprovalWorkflowService {

    private static final Set<String> ADMIN_APPROVAL_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "ADMIN");
    private static final Set<String> ALLOWED_APPROVAL_TYPES = Set.of(
            "CANDIDATE_SHORTLISTING",
            "INTERVIEW_PROGRESSION",
            "HIRING_MANAGER_APPROVAL",
            "OFFER_APPROVAL",
            "EXCEPTIONAL_DECISION"
    );

    private final ApprovalWorkflowRepository workflowRepo;
    private final ApprovalRequestRepository requestRepo;
    private final ApprovalDecisionRepository decisionRepo;
    private final OrganizationMembershipRepository membershipRepo;
    private final UserRepository userRepo;
    private final TenantAccessService tenantAccess;
    private final WorkflowGovernanceService governance;
    private final CommunicationAutomationService communicationService;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    public ApprovalWorkflowService(
            ApprovalWorkflowRepository workflowRepo,
            ApprovalRequestRepository requestRepo,
            ApprovalDecisionRepository decisionRepo,
            OrganizationMembershipRepository membershipRepo,
            UserRepository userRepo,
            TenantAccessService tenantAccess,
            WorkflowGovernanceService governance,
            CommunicationAutomationService communicationService,
            ApplicationEventPublisher eventPublisher,
            ObjectMapper objectMapper) {
        this.workflowRepo = workflowRepo;
        this.requestRepo = requestRepo;
        this.decisionRepo = decisionRepo;
        this.membershipRepo = membershipRepo;
        this.userRepo = userRepo;
        this.tenantAccess = tenantAccess;
        this.governance = governance;
        this.communicationService = communicationService;
        this.eventPublisher = eventPublisher;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<ApprovalWorkflowDto> listApprovalWorkflows(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());
        return workflowRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .map(this::toWorkflowDto)
                .toList();
    }

    @Transactional
    public ApprovalWorkflowDto createApprovalWorkflow(String actorEmail, CreateApprovalWorkflowRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_APPROVAL_ROLES);

        if (req.name() == null || req.name().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Approval workflow name is required");
        }
        String type = req.approvalType() != null ? req.approvalType().trim().toUpperCase(Locale.ROOT) : "HIRING_MANAGER_APPROVAL";
        if (!ALLOWED_APPROVAL_TYPES.contains(type)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid approvalType: " + type);
        }
        String mode = req.approvalMode() != null ? req.approvalMode().trim().toUpperCase(Locale.ROOT) : "SEQUENTIAL";
        if (!Set.of("SINGLE_LEVEL", "MULTI_LEVEL", "SEQUENTIAL").contains(mode)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid approvalMode: " + mode);
        }

        List<ApprovalLevelConfig> levels = (req.levels() != null && !req.levels().isEmpty())
                ? req.levels()
                : List.of(new ApprovalLevelConfig(1, "HIRING_MANAGER", 48));

        ApprovalWorkflow aw = new ApprovalWorkflow();
        aw.setOrganizationId(org.getId());
        aw.setName(req.name().trim());
        aw.setApprovalType(type);
        aw.setApprovalMode(mode);
        aw.setLevelsJson(writeLevels(levels));
        aw.setSlaHours(req.slaHours() != null ? Math.max(1, req.slaHours()) : 48);
        aw.setAllowDelegation(req.allowDelegation() == null || Boolean.TRUE.equals(req.allowDelegation()));
        aw.setEnabled(req.enabled() == null || Boolean.TRUE.equals(req.enabled()));
        aw.setCreatedByEmail(actorEmail);
        aw = workflowRepo.save(aw);

        governance.recordAudit(org.getId(), actorEmail, "APPROVAL", "APPROVAL_WORKFLOW_CREATED", "APPROVAL_WORKFLOW",
                String.valueOf(aw.getId()), "INFO", "Created approval chain '" + aw.getName() + "' (" + mode + ")");
        return toWorkflowDto(aw);
    }

    @Transactional(readOnly = true)
    public List<ApprovalRequestDto> listApprovalRequests(String actorEmail, Long orgId, boolean pendingOnly) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());

        List<ApprovalRequest> list = pendingOnly
                ? requestRepo.findByOrganizationIdAndStatusInOrderByDueAtAscCreatedAtDesc(
                        org.getId(), List.of("PENDING", "IN_REVIEW", "ESCALATED"))
                : requestRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId());
        return list.stream().map(r -> toRequestDto(r, org.getId())).toList();
    }

    @Transactional
    public ApprovalRequestDto createApprovalRequest(String actorEmail, CreateApprovalRequestInput req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_APPROVAL_ROLES);
        return createInternalRequest(org, actorEmail, req);
    }

    @Transactional
    public ApprovalRequestDto createInternalRequest(Organization org, String requesterEmail, CreateApprovalRequestInput req) {
        if (req.title() == null || req.title().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Approval request title is required");
        }
        String type = req.approvalType() != null ? req.approvalType().trim().toUpperCase(Locale.ROOT) : "HIRING_MANAGER_APPROVAL";
        if (!ALLOWED_APPROVAL_TYPES.contains(type)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid approvalType: " + type);
        }

        ApprovalWorkflow template = null;
        if (req.approvalWorkflowId() != null) {
            template = workflowRepo.findByIdAndOrganizationId(req.approvalWorkflowId(), org.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Approval workflow not found in organization"));
        } else {
            template = workflowRepo.findByOrganizationIdAndApprovalTypeAndEnabledTrue(org.getId(), type)
                    .stream().findFirst().orElse(null);
        }

        List<ApprovalLevelConfig> levels = template != null
                ? parseLevels(template.getLevelsJson())
                : List.of(new ApprovalLevelConfig(1, "HIRING_MANAGER", 48));

        ApprovalLevelConfig firstLevel = levels.get(0);
        ApprovalRequest ar = new ApprovalRequest();
        ar.setOrganizationId(org.getId());
        ar.setApprovalWorkflowId(template != null ? template.getId() : null);
        ar.setExecutionId(req.executionId());
        ar.setApplicationId(req.applicationId());
        ar.setApprovalType(type);
        ar.setTitle(req.title().trim());
        ar.setDescription(req.description() != null ? req.description().trim() : "");
        ar.setRequestedByEmail(requesterEmail);
        ar.setTargetResourceType(req.targetResourceType() != null ? req.targetResourceType().trim().toUpperCase(Locale.ROOT) : "CANDIDATE_APPLICATION");
        ar.setTargetResourceId(req.targetResourceId());
        ar.setCurrentLevel(1);
        ar.setTotalLevels(levels.size());
        ar.setAssignedRole(firstLevel.role());
        ar.setStatus("PENDING");
        ar.setDueAt(Instant.now().plus(firstLevel.slaHours() > 0 ? firstLevel.slaHours() : 48, ChronoUnit.HOURS));
        ar = requestRepo.save(ar);

        governance.recordAudit(org.getId(), requesterEmail, "APPROVAL", "APPROVAL_REQUEST_CREATED", "APPROVAL_REQUEST",
                String.valueOf(ar.getId()), "INFO", "Created approval request '" + ar.getTitle() + "' level 1/" + ar.getTotalLevels());

        communicationService.sendSystemTemplateOrDirect(
                org,
                "APPROVAL_REQUIRED_INAPP",
                ar.getExecutionId(),
                requesterEmail,
                "Approval queued: " + ar.getTitle(),
                "Approval request #" + ar.getId() + " waiting for role " + ar.getAssignedRole(),
                Map.of("candidateName", ar.getTitle(), "jobTitle", ar.getApprovalType(), "stageName", ar.getAssignedRole(), "dueDate", String.valueOf(ar.getDueAt()))
        );
        return toRequestDto(ar, org.getId());
    }

    @Transactional
    public ApprovalRequestDto decide(String actorEmail, Long requestId, ApprovalDecisionInput req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireMember(actor, org.getId());

        ApprovalRequest ar = requestRepo.findByIdAndOrganizationId(requestId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Approval request not found in organization"));

        if (!Set.of("PENDING", "IN_REVIEW", "ESCALATED").contains(ar.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Approval request is already finalized with status " + ar.getStatus());
        }

        OrganizationMembership membership = membershipRepo.findByOrganizationIdAndUserId(org.getId(), actor.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Organization membership required"));
        String memberRole = membership.getRole().toUpperCase(Locale.ROOT);
        Set<String> globalRoles = new HashSet<>();
        for (Role r : actor.getRoles()) {
            globalRoles.add(r.getName().toUpperCase(Locale.ROOT));
        }

        boolean isDelegate = ar.getDelegatedToEmail() != null && ar.getDelegatedToEmail().equalsIgnoreCase(actorEmail);
        boolean isOrgAdmin = "ORG_ADMIN".equals(memberRole) || globalRoles.contains("ADMIN");
        boolean matchesRequiredRole = ar.getAssignedRole().equalsIgnoreCase(memberRole) || globalRoles.contains(ar.getAssignedRole().toUpperCase(Locale.ROOT));

        if (!isDelegate && !isOrgAdmin && !matchesRequiredRole) {
            governance.recordAudit(org.getId(), actorEmail, "SECURITY", "UNAUTHORIZED_APPROVAL_ATTEMPT", "APPROVAL_REQUEST",
                    String.valueOf(ar.getId()), "WARN",
                    "Blocked approval action by role " + memberRole + "; expected " + ar.getAssignedRole());
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Insufficient approval permissions: requires role " + ar.getAssignedRole() + " or authorized delegation");
        }

        String action = req.decision() != null ? req.decision().trim().toUpperCase(Locale.ROOT) : "";
        if (!Set.of("APPROVED", "REJECTED", "DELEGATED").contains(action)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Decision must be APPROVED, REJECTED, or DELEGATED");
        }

        if ("DELEGATED".equals(action)) {
            if (req.delegateToEmail() == null || req.delegateToEmail().isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "delegateToEmail is required when delegating an approval");
            }
            User targetUser = userRepo.findByEmail(req.delegateToEmail().trim().toLowerCase(Locale.ROOT))
                    .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Delegate user not found: " + req.delegateToEmail()));
            if (!membershipRepo.existsByOrganizationIdAndUserIdAndStatus(org.getId(), targetUser.getId(), "ACTIVE")) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Delegate must be an active member of the organization");
            }
            String previousDelegate = ar.getDelegatedToEmail();
            ar.setDelegatedToEmail(targetUser.getEmail());
            ar.setAssignedToUserId(targetUser.getId());
            ar = requestRepo.save(ar);

            ApprovalDecision d = new ApprovalDecision();
            d.setApprovalRequestId(ar.getId());
            d.setOrganizationId(org.getId());
            d.setLevelNumber(ar.getCurrentLevel());
            d.setDecision("DELEGATED");
            d.setActorEmail(actorEmail);
            d.setActorRole(memberRole);
            d.setDelegatedFromEmail(previousDelegate != null ? previousDelegate : actorEmail);
            d.setComments(req.comments() != null ? req.comments().trim() : "Delegated approval to " + targetUser.getEmail());
            decisionRepo.save(d);

            governance.recordAudit(org.getId(), actorEmail, "APPROVAL", "APPROVAL_DELEGATED", "APPROVAL_REQUEST",
                    String.valueOf(ar.getId()), "INFO", "Delegated approval to " + targetUser.getEmail());
            return toRequestDto(ar, org.getId());
        }

        if ("REJECTED".equals(action) && (req.rejectionReason() == null || req.rejectionReason().isBlank())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Rejection reason is required when rejecting an approval");
        }

        ApprovalDecision decision = new ApprovalDecision();
        decision.setApprovalRequestId(ar.getId());
        decision.setOrganizationId(org.getId());
        decision.setLevelNumber(ar.getCurrentLevel());
        decision.setDecision(action);
        decision.setActorEmail(actorEmail);
        decision.setActorRole(memberRole);
        decision.setDelegatedFromEmail(isDelegate ? ar.getDelegatedToEmail() : null);
        decision.setComments(req.comments() != null ? req.comments().trim() : null);
        decision.setRejectionReason(req.rejectionReason() != null ? req.rejectionReason().trim() : null);
        decisionRepo.save(decision);

        if ("REJECTED".equals(action)) {
            ar.setStatus("REJECTED");
            ar.setCompletedAt(Instant.now());
            ar = requestRepo.save(ar);
            governance.recordAudit(org.getId(), actorEmail, "APPROVAL", "APPROVAL_REJECTED", "APPROVAL_REQUEST",
                    String.valueOf(ar.getId()), "WARN", "Rejected at level " + ar.getCurrentLevel() + ": " + req.rejectionReason());

            if (ar.getExecutionId() != null) {
                eventPublisher.publishEvent(new ApprovalCompletedEvent(
                        org.getId(), ar.getExecutionId(), ar.getId(), false, actorEmail, req.rejectionReason()));
            }
            return toRequestDto(ar, org.getId());
        }

        // APPROVED -> check if sequential next level exists
        if (ar.getCurrentLevel() < ar.getTotalLevels()) {
            List<ApprovalLevelConfig> levels = ar.getApprovalWorkflowId() != null
                    ? workflowRepo.findById(ar.getApprovalWorkflowId()).map(w -> parseLevels(w.getLevelsJson())).orElse(List.of())
                    : List.of();
            int nextLvl = ar.getCurrentLevel() + 1;
            ApprovalLevelConfig nextConfig = levels.stream()
                    .filter(l -> l.level() == nextLvl)
                    .findFirst()
                    .orElse(new ApprovalLevelConfig(nextLvl, "ORG_ADMIN", 48));

            ar.setCurrentLevel(nextLvl);
            ar.setAssignedRole(nextConfig.role());
            ar.setDelegatedToEmail(null);
            ar.setStatus("IN_REVIEW");
            ar.setDueAt(Instant.now().plus(nextConfig.slaHours() > 0 ? nextConfig.slaHours() : 48, ChronoUnit.HOURS));
            ar = requestRepo.save(ar);

            governance.recordAudit(org.getId(), actorEmail, "APPROVAL", "APPROVAL_ADVANCED", "APPROVAL_REQUEST",
                    String.valueOf(ar.getId()), "INFO",
                    "Level " + (nextLvl - 1) + " approved; advanced to level " + nextLvl + "/" + ar.getTotalLevels() + " (" + nextConfig.role() + ")");
            return toRequestDto(ar, org.getId());
        }

        ar.setStatus("APPROVED");
        ar.setCompletedAt(Instant.now());
        ar = requestRepo.save(ar);

        governance.recordAudit(org.getId(), actorEmail, "APPROVAL", "APPROVAL_COMPLETED", "APPROVAL_REQUEST",
                String.valueOf(ar.getId()), "INFO", "All approval levels completed");

        if (ar.getExecutionId() != null) {
            eventPublisher.publishEvent(new ApprovalCompletedEvent(
                    org.getId(), ar.getExecutionId(), ar.getId(), true, actorEmail, req.comments()));
        }
        return toRequestDto(ar, org.getId());
    }

    private ApprovalWorkflowDto toWorkflowDto(ApprovalWorkflow aw) {
        return new ApprovalWorkflowDto(
                aw.getId(), aw.getOrganizationId(), aw.getName(), aw.getApprovalType(),
                aw.getApprovalMode(), parseLevels(aw.getLevelsJson()), aw.getSlaHours(),
                aw.isAllowDelegation(), aw.isEnabled(), aw.getUpdatedAt()
        );
    }

    private ApprovalRequestDto toRequestDto(ApprovalRequest ar, Long orgId) {
        List<ApprovalDecisionDto> decs = decisionRepo
                .findByApprovalRequestIdAndOrganizationIdOrderByLevelNumberAscDecidedAtAsc(ar.getId(), orgId)
                .stream()
                .map(d -> new ApprovalDecisionDto(
                        d.getId(), d.getLevelNumber(), d.getDecision(), d.getActorEmail(),
                        d.getActorRole(), d.getDelegatedFromEmail(), d.getComments(),
                        d.getRejectionReason(), d.getDecidedAt()))
                .toList();
        return new ApprovalRequestDto(
                ar.getId(), ar.getOrganizationId(), ar.getApprovalWorkflowId(), ar.getExecutionId(),
                ar.getApplicationId(), ar.getApprovalType(), ar.getTitle(), ar.getDescription(),
                ar.getRequestedByEmail(), ar.getTargetResourceType(), ar.getTargetResourceId(),
                ar.getCurrentLevel(), ar.getTotalLevels(), ar.getAssignedRole(), ar.getDelegatedToEmail(),
                ar.getStatus(), ar.getDueAt(), ar.getEscalatedAt(), ar.getCompletedAt(), decs, ar.getCreatedAt()
        );
    }

    private List<ApprovalLevelConfig> parseLevels(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of(new ApprovalLevelConfig(1, "HIRING_MANAGER", 48));
        }
    }

    private String writeLevels(List<ApprovalLevelConfig> levels) {
        try {
            return objectMapper.writeValueAsString(levels);
        } catch (Exception ex) {
            return "[{\"level\":1,\"role\":\"HIRING_MANAGER\",\"slaHours\":48}]";
        }
    }
}
