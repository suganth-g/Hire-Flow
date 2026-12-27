package com.hireflow.workflow.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.workflow.dto.WorkflowPhase18Dtos.*;
import com.hireflow.workflow.entity.*;
import com.hireflow.workflow.event.ApprovalCompletedEvent;
import com.hireflow.workflow.event.RecruitmentWorkflowEvent;
import com.hireflow.workflow.repository.*;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Reliable backend-enforced workflow execution engine with:
 * - Pinned workflow version snapshots
 * - Idempotency & duplicate-event deduplication
 * - Node locking, retries, dead-letter handling, timeout tracking, cancellation
 * - Human gate pauses on APPROVAL and MANUAL_DECISION (never auto-hires/auto-rejects)
 */
@Service
public class WorkflowExecutionEngineService {

    private static final Set<String> EXEC_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "ADMIN");

    private final RecruitmentWorkflowRepository workflowRepo;
    private final WorkflowVersionRepository versionRepo;
    private final WorkflowNodeRepository nodeRepo;
    private final WorkflowConnectionRepository connRepo;
    private final WorkflowRuleRepository ruleRepo;
    private final WorkflowExecutionRecordRepository runRepo;
    private final WorkflowExecutionStepRepository stepRepo;
    private final TenantAccessService tenantAccess;
    private final WorkflowGovernanceService governance;
    private final CommunicationAutomationService communicationService;
    private final ApprovalWorkflowService approvalService;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public WorkflowExecutionEngineService(
            RecruitmentWorkflowRepository workflowRepo,
            WorkflowVersionRepository versionRepo,
            WorkflowNodeRepository nodeRepo,
            WorkflowConnectionRepository connRepo,
            WorkflowRuleRepository ruleRepo,
            WorkflowExecutionRecordRepository runRepo,
            WorkflowExecutionStepRepository stepRepo,
            TenantAccessService tenantAccess,
            WorkflowGovernanceService governance,
            CommunicationAutomationService communicationService,
            ApprovalWorkflowService approvalService,
            JdbcTemplate jdbcTemplate,
            ObjectMapper objectMapper) {
        this.workflowRepo = workflowRepo;
        this.versionRepo = versionRepo;
        this.nodeRepo = nodeRepo;
        this.connRepo = connRepo;
        this.ruleRepo = ruleRepo;
        this.runRepo = runRepo;
        this.stepRepo = stepRepo;
        this.tenantAccess = tenantAccess;
        this.governance = governance;
        this.communicationService = communicationService;
        this.approvalService = approvalService;
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<ExecutionDto> listExecutions(String actorEmail, Long orgId, String status) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());

        List<WorkflowExecutionRecord> list = (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status))
                ? runRepo.findByOrganizationIdAndStatusOrderByCreatedAtDesc(org.getId(), status.trim().toUpperCase(Locale.ROOT))
                : runRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId());
        return list.stream().limit(100).map(r -> toDto(r, false)).toList();
    }

    @Transactional(readOnly = true)
    public ExecutionDto getExecutionDetails(String actorEmail, Long executionId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());

        WorkflowExecutionRecord run = runRepo.findByIdAndOrganizationId(executionId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Workflow execution not found in organization"));
        return toDto(run, false);
    }

    @Transactional
    public ExecutionDto triggerExecution(String actorEmail, TriggerExecutionRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), EXEC_ROLES);
        return startExecutionInternal(org, actorEmail, req);
    }

    @EventListener
    @Transactional
    public void onRecruitmentEvent(RecruitmentWorkflowEvent event) {
        Organization org = tenantAccess.requireOrganization(event.organizationId());
        List<WorkflowRule> matchingRules = ruleRepo.findByOrganizationIdAndTriggerEventAndEnabledTrueOrderByPriorityOrderAsc(
                org.getId(), event.triggerEvent());

        if (matchingRules.isEmpty()) {
            return;
        }
        for (WorkflowRule rule : matchingRules) {
            boolean matches = governance.evaluateCondition(
                    rule.getConditionField(), rule.getConditionOperator(), rule.getConditionValue(), event.contextData());
            if (!matches) continue;

            if (rule.getWorkflowId() != null) {
                Optional<RecruitmentWorkflow> wfOpt = workflowRepo.findByIdAndOrganizationId(rule.getWorkflowId(), org.getId());
                if (wfOpt.isPresent() && "ACTIVE".equals(wfOpt.get().getStatus())) {
                    String scopedKey = event.idempotencyKey() + ":rule-" + rule.getId();
                    startExecutionInternal(org, event.actorEmail(), new TriggerExecutionRequest(
                            org.getId(),
                            wfOpt.get().getId(),
                            event.applicationId(),
                            event.candidateUserId(),
                            event.interviewId(),
                            event.assessmentId(),
                            event.triggerEvent(),
                            scopedKey,
                            event.contextData(),
                            false,
                            false
                    ));
                }
            } else {
                String title = "[Rule] " + rule.getName();
                String body = "Triggered automatically by " + event.triggerEvent();
                communicationService.sendSystemTemplateOrDirect(org, "APPLICATION_RECEIVED_INAPP", null,
                        event.actorEmail(), title, body, Map.of("stageName", event.triggerEvent()));
            }
        }
    }

    @EventListener
    @Transactional
    public void onApprovalCompleted(ApprovalCompletedEvent event) {
        Optional<WorkflowExecutionRecord> runOpt = runRepo.findByIdAndOrganizationId(event.executionId(), event.organizationId());
        if (runOpt.isEmpty()) return;
        WorkflowExecutionRecord run = runOpt.get();
        if (!"WAITING_APPROVAL".equals(run.getStatus())) return;

        Organization org = tenantAccess.requireOrganization(event.organizationId());
        List<WorkflowExecutionStep> steps = stepRepo.findByExecutionIdAndOrganizationIdOrderByStepOrderAscIdAsc(
                run.getId(), org.getId());

        steps.stream()
                .filter(s -> s.getNodeKey().equals(run.getCurrentNodeKey()) && "WAITING_APPROVAL".equals(s.getStatus()))
                .findFirst()
                .ifPresent(s -> {
                    s.setStatus(event.approved() ? "COMPLETED" : "CANCELLED");
                    s.setCompletedAt(Instant.now());
                    s.setOutputSummary(event.approved()
                            ? "Approved by " + event.actorEmail()
                            : "Rejected by " + event.actorEmail() + ": " + event.commentOrReason());
                    stepRepo.save(s);
                });

        if (!event.approved()) {
            run.setStatus("CANCELLED");
            run.setCompletedAt(Instant.now());
            run.setErrorMessage("Approval rejected by " + event.actorEmail() + ": " + event.commentOrReason());
            runRepo.save(run);
            governance.recordAudit(org.getId(), event.actorEmail(), "EXECUTION", "EXECUTION_STOPPED_ON_REJECTION",
                    "WORKFLOW_RUN", String.valueOf(run.getId()), "WARN", run.getErrorMessage());
            return;
        }

        advanceFromNode(org, run, event.actorEmail(), run.getCurrentNodeKey(), Map.of(), false, false);
    }

    @Transactional
    public ExecutionDto submitManualDecision(String actorEmail, Long executionId, ManualDecisionRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), EXEC_ROLES);

        WorkflowExecutionRecord run = runRepo.findByIdAndOrganizationId(executionId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Workflow execution not found in organization"));
        if (!"WAITING_MANUAL_DECISION".equals(run.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Execution is not awaiting a manual human decision");
        }

        String outcome = req.outcome() != null ? req.outcome().trim().toUpperCase(Locale.ROOT) : "";
        if (!Set.of("PROCEED", "HOLD", "REJECT").contains(outcome)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Manual decision outcome must be PROCEED, HOLD, or REJECT");
        }

        List<WorkflowExecutionStep> steps = stepRepo.findByExecutionIdAndOrganizationIdOrderByStepOrderAscIdAsc(run.getId(), org.getId());
        steps.stream()
                .filter(s -> s.getNodeKey().equals(run.getCurrentNodeKey()) && "WAITING_MANUAL_DECISION".equals(s.getStatus()))
                .findFirst()
                .ifPresent(s -> {
                    s.setStatus("COMPLETED");
                    s.setCompletedAt(Instant.now());
                    s.setOutputSummary("Manual decision " + outcome + " by " + actorEmail
                            + (req.notes() != null ? " — " + req.notes().trim() : ""));
                    stepRepo.save(s);
                });

        governance.recordAudit(org.getId(), actorEmail, "EXECUTION", "MANUAL_DECISION_RECORDED", "WORKFLOW_RUN",
                String.valueOf(run.getId()), "INFO", "Manual decision: " + outcome);

        if ("PROCEED".equals(outcome)) {
            advanceFromNode(org, run, actorEmail, run.getCurrentNodeKey(), Map.of("decision", outcome), false, false);
        } else {
            run.setStatus("CANCELLED");
            run.setCompletedAt(Instant.now());
            run.setErrorMessage("Workflow stopped cleanly after human decision: " + outcome);
            runRepo.save(run);
        }
        return toDto(run, false);
    }

    @Transactional
    public ExecutionDto retryExecution(String actorEmail, Long executionId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), EXEC_ROLES);

        WorkflowExecutionRecord run = runRepo.findByIdAndOrganizationId(executionId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Workflow execution not found in organization"));
        if (!Set.of("FAILED", "DEAD_LETTER", "TIMED_OUT").contains(run.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only FAILED, TIMED_OUT, or DEAD_LETTER runs can be retried");
        }
        if (run.getAttemptCount() >= run.getMaxAttempts()) {
            run.setMaxAttempts(run.getMaxAttempts() + 1);
        }

        acquireLock(run, actorEmail);
        run.setStatus("RUNNING");
        run.setErrorMessage(null);
        run.setDeadLetterReason(null);
        run.setAttemptCount(run.getAttemptCount() + 1);
        runRepo.save(run);

        String resumeFrom = run.getCurrentNodeKey();
        List<WorkflowNode> nodes = nodeRepo.findByWorkflowVersionIdAndOrganizationIdOrderByStageOrderAscIdAsc(
                run.getWorkflowVersionId(), org.getId());
        WorkflowNode currentNode = nodes.stream().filter(n -> n.getNodeKey().equals(resumeFrom)).findFirst().orElse(null);
        if (currentNode != null) {
            executeNodeAndContinue(org, run, actorEmail, currentNode, nodes,
                    connRepo.findByWorkflowVersionIdAndOrganizationIdOrderByPriorityOrderAscIdAsc(run.getWorkflowVersionId(), org.getId()),
                    parseContext(run.getPayloadJson()), false, false);
        }

        governance.recordAudit(org.getId(), actorEmail, "EXECUTION", "EXECUTION_RETRIED", "WORKFLOW_RUN",
                String.valueOf(run.getId()), "INFO", "Manual retry attempt #" + run.getAttemptCount() + " -> status=" + run.getStatus());
        return toDto(runRepo.findById(run.getId()).orElse(run), false);
    }

    @Transactional
    public ExecutionDto cancelExecution(String actorEmail, Long executionId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), EXEC_ROLES);

        WorkflowExecutionRecord run = runRepo.findByIdAndOrganizationId(executionId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Workflow execution not found in organization"));
        if (Set.of("COMPLETED", "CANCELLED").contains(run.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Execution is already " + run.getStatus());
        }

        run.setStatus("CANCELLED");
        run.setCompletedAt(Instant.now());
        run.setLockOwner(null);
        run.setLockedUntil(null);
        run = runRepo.save(run);

        for (WorkflowExecutionStep s : stepRepo.findByExecutionIdAndOrganizationIdOrderByStepOrderAscIdAsc(run.getId(), org.getId())) {
            if (Set.of("PENDING", "RUNNING", "WAITING_APPROVAL", "WAITING_MANUAL_DECISION").contains(s.getStatus())) {
                s.setStatus("CANCELLED");
                s.setCompletedAt(Instant.now());
                stepRepo.save(s);
            }
        }
        governance.recordAudit(org.getId(), actorEmail, "EXECUTION", "EXECUTION_CANCELLED", "WORKFLOW_RUN",
                String.valueOf(run.getId()), "WARN", "Execution cancelled by operator");
        return toDto(run, false);
    }

    // --- Core Internal Runner ---
    private ExecutionDto startExecutionInternal(Organization org, String actorEmail, TriggerExecutionRequest req) {
        String rawKey = (req.idempotencyKey() != null && !req.idempotencyKey().isBlank())
                ? req.idempotencyKey().trim()
                : UUID.randomUUID().toString();
        String scopedKey = org.getId() + ":" + rawKey;

        Optional<WorkflowExecutionRecord> duplicate = runRepo.findByIdempotencyKey(scopedKey);
        if (duplicate.isPresent()) {
            return toDto(duplicate.get(), true);
        }

        RecruitmentWorkflow wf = resolveTargetWorkflow(org.getId(), req.workflowId());
        if (!"ACTIVE".equals(wf.getStatus()) || wf.getPublishedVersion() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Workflow must be published and ACTIVE before execution");
        }

        WorkflowVersion pinnedVer = versionRepo.findByWorkflowIdAndOrganizationIdAndVersionNumber(
                        wf.getId(), org.getId(), wf.getPublishedVersion())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Published workflow version snapshot not found"));

        List<WorkflowNode> nodes = nodeRepo.findByWorkflowVersionIdAndOrganizationIdOrderByStageOrderAscIdAsc(
                pinnedVer.getId(), org.getId());
        List<WorkflowConnection> conns = connRepo.findByWorkflowVersionIdAndOrganizationIdOrderByPriorityOrderAscIdAsc(
                pinnedVer.getId(), org.getId());

        WorkflowNode startNode = nodes.stream()
                .filter(n -> "START".equals(n.getNodeType()))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Published workflow version missing START node"));

        WorkflowExecutionRecord run = new WorkflowExecutionRecord();
        run.setOrganizationId(org.getId());
        run.setWorkflowId(wf.getId());
        run.setWorkflowVersionId(pinnedVer.getId());
        run.setVersionNumber(pinnedVer.getVersionNumber());
        run.setApplicationId(req.applicationId());
        run.setCandidateUserId(req.candidateUserId());
        run.setInterviewId(req.interviewId());
        run.setAssessmentId(req.assessmentId());
        run.setTriggerEvent(req.triggerEvent() != null && !req.triggerEvent().isBlank()
                ? req.triggerEvent().trim().toUpperCase(Locale.ROOT)
                : "MANUAL_TRIGGER");
        run.setIdempotencyKey(scopedKey);
        run.setCurrentNodeKey(startNode.getNodeKey());
        run.setStatus("RUNNING");
        run.setAttemptCount(1);
        run.setMaxAttempts(3);
        run.setTriggeredByEmail(actorEmail);
        run.setPayloadJson(writeJson(req.contextData() != null ? req.contextData() : Map.of()));
        run.setStartedAt(Instant.now());
        run.setTimeoutAt(Instant.now().plus(startNode.getTimeoutHours(), ChronoUnit.HOURS));
        acquireLock(run, actorEmail);
        run = runRepo.save(run);

        governance.recordAudit(org.getId(), actorEmail, "EXECUTION", "EXECUTION_STARTED", "WORKFLOW_RUN",
                String.valueOf(run.getId()), "INFO",
                "Started workflow #" + wf.getId() + " v" + pinnedVer.getVersionNumber() + " trigger=" + run.getTriggerEvent());

        executeNodeAndContinue(org, run, actorEmail, startNode, nodes, conns,
                req.contextData() != null ? req.contextData() : Map.of(),
                Boolean.TRUE.equals(req.simulateFailure()),
                Boolean.TRUE.equals(req.simulateTimeout()));

        return toDto(runRepo.findById(run.getId()).orElse(run), false);
    }

    private void executeNodeAndContinue(
            Organization org, WorkflowExecutionRecord run, String actorEmail,
            WorkflowNode node, List<WorkflowNode> nodes, List<WorkflowConnection> conns,
            Map<String, Object> context, boolean simulateFailure, boolean simulateTimeout) {

        run.setCurrentNodeKey(node.getNodeKey());
        run.setTimeoutAt(Instant.now().plus(node.getTimeoutHours(), ChronoUnit.HOURS));
        runRepo.save(run);

        long t0 = System.currentTimeMillis();
        WorkflowExecutionStep step = new WorkflowExecutionStep();
        step.setExecutionId(run.getId());
        step.setOrganizationId(org.getId());
        step.setNodeKey(node.getNodeKey());
        step.setNodeType(node.getNodeType());
        step.setNodeLabel(node.getLabel());
        step.setStepOrder(node.getStageOrder());
        step.setAttemptCount(run.getAttemptCount());
        step.setStartedAt(Instant.now());
        step.setDueAt(Instant.now().plus(node.getSlaHours(), ChronoUnit.HOURS));
        step.setInputSummary("Version v" + run.getVersionNumber() + " trigger=" + run.getTriggerEvent());

        if (simulateTimeout && !"START".equals(node.getNodeType())) {
            step.setStatus("TIMED_OUT");
            step.setCompletedAt(Instant.now());
            step.setDurationMs(System.currentTimeMillis() - t0);
            step.setErrorMessage("Stage SLA/execution timeout exceeded threshold (" + node.getTimeoutHours() + "h)");
            stepRepo.save(step);

            run.setStatus("TIMED_OUT");
            run.setErrorMessage(step.getErrorMessage());
            releaseLock(run);
            runRepo.save(run);
            return;
        }

        if (simulateFailure && !"START".equals(node.getNodeType())) {
            String err = "Simulated transient execution failure at stage " + node.getLabel();
            step.setStatus("FAILED");
            step.setCompletedAt(Instant.now());
            step.setDurationMs(System.currentTimeMillis() - t0);
            step.setErrorMessage(err);
            stepRepo.save(step);

            if (run.getAttemptCount() >= run.getMaxAttempts()) {
                run.setStatus("DEAD_LETTER");
                run.setDeadLetterReason("Exhausted max attempts (" + run.getMaxAttempts() + ") at node " + node.getNodeKey());
            } else {
                run.setStatus("FAILED");
                run.setNextRetryAt(Instant.now().plus(5L * run.getAttemptCount(), ChronoUnit.MINUTES));
            }
            run.setErrorMessage(err);
            releaseLock(run);
            runRepo.save(run);
            return;
        }

        // Validate entry conditions using safe restricted condition model
        List<ConditionRuleDto> entryRules = parseConditionRules(node.getEntryConditionsJson());
        for (ConditionRuleDto rule : entryRules) {
            if (!governance.evaluateCondition(rule.field(), rule.operator(), rule.value(), context)) {
                step.setStatus("FAILED");
                step.setCompletedAt(Instant.now());
                step.setDurationMs(System.currentTimeMillis() - t0);
                step.setErrorMessage("Entry condition failed: " + rule.field() + " " + rule.operator() + " " + rule.value());
                stepRepo.save(step);
                run.setStatus("FAILED");
                run.setErrorMessage(step.getErrorMessage());
                releaseLock(run);
                runRepo.save(run);
                return;
            }
        }

        // Execute node behavior safely
        switch (node.getNodeType()) {
            case "APPROVAL" -> {
                ApprovalRequestDto ar = approvalService.createInternalRequest(org, actorEmail, new CreateApprovalRequestInput(
                        org.getId(), null, run.getId(), run.getApplicationId(),
                        "HIRING_MANAGER_APPROVAL",
                        "Workflow Approval: " + node.getLabel(),
                        "Paused execution #" + run.getId() + " awaiting authorized approval",
                        "WORKFLOW_RUN",
                        String.valueOf(run.getId())
                ));
                step.setStatus("WAITING_APPROVAL");
                step.setDurationMs(System.currentTimeMillis() - t0);
                step.setOutputSummary("Spawned approval request #" + ar.id() + " for role " + ar.assignedRole());
                stepRepo.save(step);

                run.setStatus("WAITING_APPROVAL");
                releaseLock(run);
                runRepo.save(run);
                return;
            }
            case "MANUAL_DECISION" -> {
                step.setStatus("WAITING_MANUAL_DECISION");
                step.setDurationMs(System.currentTimeMillis() - t0);
                step.setOutputSummary("Paused pending explicit human hiring decision (auto-hire/reject disabled)");
                stepRepo.save(step);

                run.setStatus("WAITING_MANUAL_DECISION");
                releaseLock(run);
                runRepo.save(run);
                return;
            }
            case "END" -> {
                step.setStatus("COMPLETED");
                step.setCompletedAt(Instant.now());
                step.setDurationMs(System.currentTimeMillis() - t0);
                step.setOutputSummary("Workflow completed cleanly");
                stepRepo.save(step);

                run.setStatus("COMPLETED");
                run.setCompletedAt(Instant.now());
                releaseLock(run);
                runRepo.save(run);
                return;
            }
            default -> {
                String summary = runStandardStageAction(org, run, actorEmail, node);
                step.setStatus("COMPLETED");
                step.setCompletedAt(Instant.now());
                step.setDurationMs(System.currentTimeMillis() - t0);
                step.setOutputSummary(summary);
                stepRepo.save(step);
            }
        }

        // Advance to next connected node
        Optional<WorkflowConnection> nextConn = conns.stream()
                .filter(c -> c.getSourceNodeKey().equals(node.getNodeKey()))
                .findFirst();
        if (nextConn.isEmpty()) {
            run.setStatus("COMPLETED");
            run.setCompletedAt(Instant.now());
            releaseLock(run);
            runRepo.save(run);
            return;
        }
        String targetKey = nextConn.get().getTargetNodeKey();
        WorkflowNode nextNode = nodes.stream().filter(n -> n.getNodeKey().equals(targetKey)).findFirst().orElse(null);
        if (nextNode == null) {
            run.setStatus("FAILED");
            run.setErrorMessage("Broken transition target node: " + targetKey);
            releaseLock(run);
            runRepo.save(run);
            return;
        }
        executeNodeAndContinue(org, run, actorEmail, nextNode, nodes, conns, context, simulateFailure, simulateTimeout);
    }

    private void advanceFromNode(
            Organization org, WorkflowExecutionRecord run, String actorEmail,
            String completedNodeKey, Map<String, Object> context, boolean simFail, boolean simTimeout) {
        List<WorkflowNode> nodes = nodeRepo.findByWorkflowVersionIdAndOrganizationIdOrderByStageOrderAscIdAsc(
                run.getWorkflowVersionId(), org.getId());
        List<WorkflowConnection> conns = connRepo.findByWorkflowVersionIdAndOrganizationIdOrderByPriorityOrderAscIdAsc(
                run.getWorkflowVersionId(), org.getId());

        Optional<WorkflowConnection> nextConn = conns.stream()
                .filter(c -> c.getSourceNodeKey().equals(completedNodeKey))
                .findFirst();
        if (nextConn.isEmpty()) {
            run.setStatus("COMPLETED");
            run.setCompletedAt(Instant.now());
            releaseLock(run);
            runRepo.save(run);
            return;
        }
        WorkflowNode nextNode = nodes.stream()
                .filter(n -> n.getNodeKey().equals(nextConn.get().getTargetNodeKey()))
                .findFirst().orElse(null);
        if (nextNode == null) {
            run.setStatus("COMPLETED");
            run.setCompletedAt(Instant.now());
            releaseLock(run);
            runRepo.save(run);
            return;
        }
        run.setStatus("RUNNING");
        acquireLock(run, actorEmail);
        runRepo.save(run);
        executeNodeAndContinue(org, run, actorEmail, nextNode, nodes, conns, context, simFail, simTimeout);
    }

    private String runStandardStageAction(Organization org, WorkflowExecutionRecord run, String actorEmail, WorkflowNode node) {
        if ("NOTIFICATION".equals(node.getNodeType()) || "APPLICATION_RECEIVED".equals(node.getNodeType())) {
            communicationService.sendSystemTemplateOrDirect(
                    org, "APPLICATION_RECEIVED_INAPP", run.getId(), actorEmail,
                    "[Workflow] " + node.getLabel(),
                    "Stage '" + node.getLabel() + "' executed for trigger " + run.getTriggerEvent(),
                    Map.of("candidateName", actorEmail, "jobTitle", "Workflow #" + run.getWorkflowId(),
                            "stageName", node.getLabel(), "dueDate", String.valueOf(run.getTimeoutAt())));
            return "Dispatched persistent stage notification";
        }
        if ("RESUME_REVIEW".equals(node.getNodeType()) || "RECRUITER_SCREENING".equals(node.getNodeType())
                || "HIRING_MANAGER_REVIEW".equals(node.getNodeType()) || "OFFER_PREPARATION".equals(node.getNodeType())) {
            jdbcTemplate.update(
                    "INSERT INTO recruitment_tasks (organization_id, title, description, priority, status) VALUES (?, ?, ?, 'MEDIUM', 'TODO')",
                    org.getId(),
                    "[Stage] " + node.getLabel(),
                    "Workflow run #" + run.getId() + " (" + node.getNodeType() + ")"
            );
            return "Created recruitment task in organization #" + org.getId();
        }
        return "Completed stage " + node.getNodeType();
    }

    private void acquireLock(WorkflowExecutionRecord run, String actorEmail) {
        run.setLockOwner("node-" + actorEmail + "-" + UUID.randomUUID().toString().substring(0, 6));
        run.setLockedUntil(Instant.now().plus(5, ChronoUnit.MINUTES));
    }

    private void releaseLock(WorkflowExecutionRecord run) {
        run.setLockOwner(null);
        run.setLockedUntil(null);
    }

    private RecruitmentWorkflow resolveTargetWorkflow(Long orgId, Long workflowId) {
        if (workflowId != null) {
            return workflowRepo.findByIdAndOrganizationId(workflowId, orgId)
                    .orElseThrow(() -> new ResourceNotFoundException("Workflow not found in organization"));
        }
        return workflowRepo.findByOrganizationIdAndStatusOrderByUpdatedAtDesc(orgId, "ACTIVE").stream()
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "No ACTIVE workflow found in organization"));
    }

    private ExecutionDto toDto(WorkflowExecutionRecord r, boolean deduplicated) {
        String wfName = workflowRepo.findById(r.getWorkflowId()).map(RecruitmentWorkflow::getName).orElse("Workflow #" + r.getWorkflowId());
        List<ExecutionStepDto> steps = stepRepo.findByExecutionIdAndOrganizationIdOrderByStepOrderAscIdAsc(
                        r.getId(), r.getOrganizationId())
                .stream()
                .map(s -> new ExecutionStepDto(
                        s.getId(), s.getNodeKey(), s.getNodeType(), s.getNodeLabel(),
                        s.getStepOrder(), s.getStatus(), s.getAttemptCount(), s.getDurationMs(),
                        s.getDueAt(), s.getStartedAt(), s.getCompletedAt(),
                        s.getInputSummary(), s.getOutputSummary(), s.getErrorMessage()
                )).toList();
        return new ExecutionDto(
                r.getId(), r.getOrganizationId(), r.getWorkflowId(), wfName,
                r.getWorkflowVersionId(), r.getVersionNumber(), r.getApplicationId(),
                r.getInterviewId(), r.getAssessmentId(), r.getTriggerEvent(),
                r.getIdempotencyKey(), r.getCurrentNodeKey(), r.getStatus(),
                r.getAttemptCount(), r.getMaxAttempts(), r.getLockOwner(),
                r.getTimeoutAt(), r.getStartedAt(), r.getCompletedAt(),
                r.getTriggeredByEmail(), r.getErrorMessage(), r.getDeadLetterReason(),
                deduplicated, steps, r.getCreatedAt()
        );
    }

    private List<ConditionRuleDto> parseConditionRules(String json) {
        try {
            if (json == null || json.isBlank() || "[]".equals(json.trim())) return List.of();
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private Map<String, Object> parseContext(String json) {
        try {
            if (json == null || json.isBlank()) return Map.of();
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
