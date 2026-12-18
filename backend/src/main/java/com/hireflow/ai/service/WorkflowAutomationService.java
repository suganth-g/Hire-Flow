package com.hireflow.ai.service;

import com.hireflow.ai.entity.WorkflowAutomation;
import com.hireflow.ai.entity.WorkflowExecution;
import com.hireflow.ai.repository.WorkflowAutomationRepository;
import com.hireflow.ai.repository.WorkflowExecutionRepository;
import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.notification.service.NotificationService;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class WorkflowAutomationService {

    private static final int MAX_LOOP_DEPTH = 3;
    private static final Set<String> WORKFLOW_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "ADMIN");

    public record CreateWorkflowRequest(
            Long organizationId, String name, String triggerEvent, String actionType,
            String actionConfig, boolean requireHumanApproval, boolean enabled
    ) {}

    public record TriggerWorkflowRequest(
            Long organizationId, Long workflowId, String triggerEvent, String idempotencyKey,
            int loopDepth, String payloadSummary
    ) {}

    public record WorkflowDto(
            Long id, Long organizationId, String name, String triggerEvent, String actionType,
            String actionConfig, int version, boolean requireHumanApproval, boolean enabled, Instant updatedAt
    ) {}

    public record ExecutionDto(
            Long id, Long workflowId, Long organizationId, String triggerEvent, String idempotencyKey,
            String status, int retryCount, int loopDepth, boolean requiresApproval,
            String approvedByEmail, String resultMessage, boolean deduplicated, Instant createdAt
    ) {}

    private final WorkflowAutomationRepository workflowRepo;
    private final WorkflowExecutionRepository execRepo;
    private final TenantAccessService tenantAccess;
    private final NotificationService notificationService;
    private final AiOrchestrationService orchestration;
    private final JdbcTemplate jdbcTemplate;

    public WorkflowAutomationService(
            WorkflowAutomationRepository workflowRepo,
            WorkflowExecutionRepository execRepo,
            TenantAccessService tenantAccess,
            NotificationService notificationService,
            AiOrchestrationService orchestration,
            JdbcTemplate jdbcTemplate) {
        this.workflowRepo = workflowRepo;
        this.execRepo = execRepo;
        this.tenantAccess = tenantAccess;
        this.notificationService = notificationService;
        this.orchestration = orchestration;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public List<WorkflowDto> listWorkflows(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), WORKFLOW_ROLES);
        return workflowRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream().map(this::toDto).toList();
    }

    @Transactional
    public WorkflowDto createWorkflow(String actorEmail, CreateWorkflowRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), WORKFLOW_ROLES);

        if (req.name() == null || req.name().isBlank() || req.triggerEvent() == null || req.triggerEvent().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Workflow name and trigger event are required");
        }

        WorkflowAutomation wf = new WorkflowAutomation();
        wf.setOrganizationId(org.getId());
        wf.setName(req.name().trim());
        wf.setTriggerEvent(req.triggerEvent().trim().toUpperCase(Locale.ROOT));
        wf.setActionType(req.actionType() != null && !req.actionType().isBlank()
                ? req.actionType().trim().toUpperCase(Locale.ROOT) : "CREATE_TASK");
        wf.setActionConfig(req.actionConfig() != null ? req.actionConfig().trim() : "{}");
        wf.setVersion(1);
        wf.setRequireHumanApproval(req.requireHumanApproval());
        wf.setEnabled(req.enabled());
        wf = workflowRepo.save(wf);

        tenantAccess.recordAudit(org, actorEmail, "WORKFLOW_CREATED", "WORKFLOW", String.valueOf(wf.getId()));
        return toDto(wf);
    }

    @Transactional
    public WorkflowDto toggleWorkflow(String actorEmail, Long workflowId, Long orgId, boolean enabled) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), WORKFLOW_ROLES);

        WorkflowAutomation wf = workflowRepo.findByIdAndOrganizationId(workflowId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Workflow rule not found in this organization"));
        wf.setEnabled(enabled);
        wf.setVersion(wf.getVersion() + 1);
        wf = workflowRepo.save(wf);
        tenantAccess.recordAudit(org, actorEmail, "WORKFLOW_UPDATED", "WORKFLOW", String.valueOf(wf.getId()));
        return toDto(wf);
    }

    @Transactional
    public ExecutionDto trigger(String actorEmail, TriggerWorkflowRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), WORKFLOW_ROLES);

        if (req.loopDepth() >= MAX_LOOP_DEPTH) {
            orchestration.logGovernance(org.getId(), actorEmail, "WORKFLOW_LOOP_PREVENTED", "WARN",
                    "Prevented workflow loop at depth=" + req.loopDepth());
            throw new ApiException(HttpStatus.BAD_REQUEST, "Workflow infinite-loop safeguard triggered (max loop depth = " + MAX_LOOP_DEPTH + ")");
        }

        String idempKey = req.idempotencyKey() != null && !req.idempotencyKey().isBlank()
                ? org.getId() + ":" + req.idempotencyKey().trim()
                : org.getId() + ":" + UUID.randomUUID();

        Optional<WorkflowExecution> existing = execRepo.findByIdempotencyKey(idempKey);
        if (existing.isPresent()) {
            return toExecDto(existing.get(), true);
        }

        WorkflowAutomation wf = null;
        if (req.workflowId() != null) {
            wf = workflowRepo.findByIdAndOrganizationId(req.workflowId(), org.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Workflow rule not found in this organization"));
        } else if (req.triggerEvent() != null) {
            wf = workflowRepo.findByOrganizationIdAndTriggerEventAndEnabledTrue(
                    org.getId(), req.triggerEvent().trim().toUpperCase(Locale.ROOT)).stream().findFirst().orElse(null);
        }

        if (wf != null && !wf.isEnabled()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Workflow automation is currently disabled");
        }

        String eventName = wf != null ? wf.getTriggerEvent() : (req.triggerEvent() != null ? req.triggerEvent() : "MANUAL_TRIGGER");
        String actionType = wf != null ? wf.getActionType() : "CREATE_TASK";
        boolean requiresApproval = wf != null && wf.isRequireHumanApproval();

        WorkflowExecution exec = new WorkflowExecution();
        exec.setWorkflowId(wf != null ? wf.getId() : null);
        exec.setOrganizationId(org.getId());
        exec.setTriggerEvent(eventName);
        exec.setIdempotencyKey(idempKey);
        exec.setLoopDepth(req.loopDepth());
        exec.setRequiresApproval(requiresApproval);
        exec.setPayloadSummary(req.payloadSummary());

        if (requiresApproval) {
            exec.setStatus("AWAITING_HUMAN_APPROVAL");
            exec.setResultMessage("Action '" + actionType + "' queued pending human approval.");
        } else {
            String outcome = executeAction(org, actor, wf, actionType, eventName, req.payloadSummary());
            exec.setStatus("COMPLETED");
            exec.setResultMessage(outcome);
        }
        exec = execRepo.save(exec);
        tenantAccess.recordAudit(org, actorEmail, "WORKFLOW_TRIGGERED", "WORKFLOW_EXECUTION", String.valueOf(exec.getId()));
        return toExecDto(exec, false);
    }

    @Transactional
    public ExecutionDto approveExecution(String actorEmail, Long executionId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), WORKFLOW_ROLES);

        WorkflowExecution exec = execRepo.findByIdAndOrganizationId(executionId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Workflow execution not found in this organization"));
        if (!"AWAITING_HUMAN_APPROVAL".equals(exec.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Workflow execution is not awaiting human approval");
        }

        WorkflowAutomation wf = exec.getWorkflowId() != null ? workflowRepo.findById(exec.getWorkflowId()).orElse(null) : null;
        String actionType = wf != null ? wf.getActionType() : "CREATE_TASK";
        String outcome = executeAction(org, actor, wf, actionType, exec.getTriggerEvent(), exec.getPayloadSummary());

        exec.setStatus("COMPLETED");
        exec.setApprovedByEmail(actorEmail);
        exec.setApprovedAt(Instant.now());
        exec.setResultMessage("Approved by " + actorEmail + ": " + outcome);
        exec = execRepo.save(exec);

        orchestration.recordApproval(org.getId(), null, "WORKFLOW_EXECUTION", String.valueOf(exec.getId()),
                true, actorEmail, "Human approved automated workflow execution");
        return toExecDto(exec, false);
    }

    @Transactional(readOnly = true)
    public List<ExecutionDto> listExecutions(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), WORKFLOW_ROLES);
        return execRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .limit(50)
                .map(e -> toExecDto(e, false))
                .toList();
    }

    private String executeAction(Organization org, User actor, WorkflowAutomation wf, String actionType, String eventName, String summary) {
        String title = "[Workflow] " + (wf != null ? wf.getName() : eventName);
        String msg = summary != null && !summary.isBlank() ? summary : "Triggered automatically on event " + eventName;

        if ("NOTIFY_TEAM".equals(actionType) || "SEND_REMINDER".equals(actionType)) {
            notificationService.createNotification(actor, title, msg, "WORKFLOW_AUTOMATION", eventName);
            return "Created persistent notification for " + actor.getEmail();
        }
        jdbcTemplate.update(
                "INSERT INTO recruitment_tasks (organization_id, title, description, priority, status, assigned_to) VALUES (?, ?, ?, 'HIGH', 'TODO', ?)",
                org.getId(), title, msg, actor.getId());
        notificationService.createNotification(actor, title, "Recruitment task created: " + msg, "WORKFLOW_TASK", eventName);
        return "Created recruitment task & notification in organization #" + org.getId();
    }

    private WorkflowDto toDto(WorkflowAutomation w) {
        return new WorkflowDto(w.getId(), w.getOrganizationId(), w.getName(), w.getTriggerEvent(),
                w.getActionType(), w.getActionConfig(), w.getVersion(), w.isRequireHumanApproval(),
                w.isEnabled(), w.getUpdatedAt());
    }

    private ExecutionDto toExecDto(WorkflowExecution e, boolean deduplicated) {
        return new ExecutionDto(e.getId(), e.getWorkflowId(), e.getOrganizationId(), e.getTriggerEvent(),
                e.getIdempotencyKey(), e.getStatus(), e.getRetryCount(), e.getLoopDepth(),
                e.isRequiresApproval(), e.getApprovedByEmail(), e.getResultMessage(), deduplicated, e.getCreatedAt());
    }
}
