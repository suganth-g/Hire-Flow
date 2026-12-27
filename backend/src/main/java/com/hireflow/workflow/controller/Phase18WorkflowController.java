package com.hireflow.workflow.controller;

import com.hireflow.common.dto.ApiResponse;
import com.hireflow.workflow.dto.WorkflowPhase18Dtos.*;
import com.hireflow.workflow.service.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/workflows")
public class Phase18WorkflowController {

    private final WorkflowBuilderService builderService;
    private final WorkflowExecutionEngineService executionService;
    private final ApprovalWorkflowService approvalService;
    private final CommunicationAutomationService communicationService;
    private final InterviewAssessmentAutomationService assignmentService;
    private final SlaEscalationService slaService;
    private final WorkflowAnalyticsService analyticsService;

    public Phase18WorkflowController(
            WorkflowBuilderService builderService,
            WorkflowExecutionEngineService executionService,
            ApprovalWorkflowService approvalService,
            CommunicationAutomationService communicationService,
            InterviewAssessmentAutomationService assignmentService,
            SlaEscalationService slaService,
            WorkflowAnalyticsService analyticsService) {
        this.builderService = builderService;
        this.executionService = executionService;
        this.approvalService = approvalService;
        this.communicationService = communicationService;
        this.assignmentService = assignmentService;
        this.slaService = slaService;
        this.analyticsService = analyticsService;
    }

    // --- 1. Visual Workflow Builder ---
    @GetMapping
    public ResponseEntity<ApiResponse<List<WorkflowSummaryDto>>> listWorkflows(
            Authentication auth,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(ApiResponse.ok("Workflows loaded",
                builderService.listWorkflows(auth.getName(), organizationId, status)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<WorkflowDetailDto>> getWorkflow(
            Authentication auth, @PathVariable Long id, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Workflow detail loaded",
                builderService.getWorkflowDetail(auth.getName(), id, organizationId)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<WorkflowDetailDto>> createWorkflow(
            Authentication auth, @RequestBody CreateWorkflowRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Workflow created", builderService.createWorkflow(auth.getName(), req)));
    }

    @PutMapping("/{id}/draft")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<WorkflowDetailDto>> saveDraft(
            Authentication auth, @PathVariable Long id, @RequestBody SaveDraftRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Workflow draft saved",
                builderService.saveDraft(auth.getName(), id, req)));
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<WorkflowDetailDto>> publish(
            Authentication auth, @PathVariable Long id, @RequestBody(required = false) PublishWorkflowRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Workflow version published",
                builderService.publishWorkflow(auth.getName(), id, req)));
    }

    @PostMapping("/{id}/duplicate")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<WorkflowDetailDto>> duplicate(
            Authentication auth, @PathVariable Long id, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Workflow duplicated", builderService.duplicateWorkflow(auth.getName(), id, organizationId)));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<WorkflowSummaryDto>> updateStatus(
            Authentication auth, @PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        String status = body.get("status") != null ? body.get("status").toString() : "";
        return ResponseEntity.ok(ApiResponse.ok("Workflow status updated",
                builderService.updateStatus(auth.getName(), id, orgId, status)));
    }

    @PostMapping("/validate-preview")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<ValidationResultDto>> validatePreview(
            Authentication auth, @RequestBody SaveDraftRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Workflow graph validated",
                builderService.previewValidation(auth.getName(), req.organizationId(), req)));
    }

    // --- 2. Automation Rules ---
    @GetMapping("/rules")
    public ResponseEntity<ApiResponse<List<WorkflowRuleDto>>> listRules(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Automation rules loaded",
                builderService.listRules(auth.getName(), organizationId)));
    }

    @PostMapping("/rules")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<WorkflowRuleDto>> createRule(
            Authentication auth, @RequestBody SaveRuleRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Automation rule saved", builderService.createRule(auth.getName(), req)));
    }

    @PutMapping("/rules/{ruleId}/toggle")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<WorkflowRuleDto>> toggleRule(
            Authentication auth, @PathVariable Long ruleId, @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
        return ResponseEntity.ok(ApiResponse.ok("Automation rule updated",
                builderService.toggleRule(auth.getName(), ruleId, orgId, enabled)));
    }

    // --- 3. Workflow Execution Engine ---
    @GetMapping("/executions")
    public ResponseEntity<ApiResponse<List<ExecutionDto>>> listExecutions(
            Authentication auth,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(ApiResponse.ok("Workflow executions loaded",
                executionService.listExecutions(auth.getName(), organizationId, status)));
    }

    @GetMapping("/executions/{id}")
    public ResponseEntity<ApiResponse<ExecutionDto>> getExecution(
            Authentication auth, @PathVariable Long id, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Execution details loaded",
                executionService.getExecutionDetails(auth.getName(), id, organizationId)));
    }

    @PostMapping("/executions/trigger")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<ExecutionDto>> triggerExecution(
            Authentication auth, @RequestBody TriggerExecutionRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Workflow execution processed",
                executionService.triggerExecution(auth.getName(), req)));
    }

    @PostMapping("/executions/{id}/retry")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<ExecutionDto>> retryExecution(
            Authentication auth, @PathVariable Long id, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Workflow execution retried",
                executionService.retryExecution(auth.getName(), id, organizationId)));
    }

    @PostMapping("/executions/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<ExecutionDto>> cancelExecution(
            Authentication auth, @PathVariable Long id, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Workflow execution cancelled",
                executionService.cancelExecution(auth.getName(), id, organizationId)));
    }

    @PostMapping("/executions/{id}/manual-decision")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<ExecutionDto>> submitManualDecision(
            Authentication auth, @PathVariable Long id, @RequestBody ManualDecisionRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Manual hiring decision recorded",
                executionService.submitManualDecision(auth.getName(), id, req)));
    }

    // --- 4. Approval Workflows & Pending Requests ---
    @GetMapping("/approval-chains")
    public ResponseEntity<ApiResponse<List<ApprovalWorkflowDto>>> listApprovalChains(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Approval workflows loaded",
                approvalService.listApprovalWorkflows(auth.getName(), organizationId)));
    }

    @PostMapping("/approval-chains")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<ApprovalWorkflowDto>> createApprovalChain(
            Authentication auth, @RequestBody CreateApprovalWorkflowRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Approval workflow created", approvalService.createApprovalWorkflow(auth.getName(), req)));
    }

    @GetMapping("/approval-requests")
    public ResponseEntity<ApiResponse<List<ApprovalRequestDto>>> listApprovalRequests(
            Authentication auth,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(defaultValue = "false") boolean pendingOnly) {
        return ResponseEntity.ok(ApiResponse.ok("Approval requests loaded",
                approvalService.listApprovalRequests(auth.getName(), organizationId, pendingOnly)));
    }

    @PostMapping("/approval-requests")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<ApprovalRequestDto>> createApprovalRequest(
            Authentication auth, @RequestBody CreateApprovalRequestInput req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Approval request submitted", approvalService.createApprovalRequest(auth.getName(), req)));
    }

    @PostMapping("/approval-requests/{id}/decide")
    public ResponseEntity<ApiResponse<ApprovalRequestDto>> decideApproval(
            Authentication auth, @PathVariable Long id, @RequestBody ApprovalDecisionInput req) {
        return ResponseEntity.ok(ApiResponse.ok("Approval decision processed",
                approvalService.decide(auth.getName(), id, req)));
    }

    // --- 5. Interview & Assessment Automation ---
    @GetMapping("/operations/assignments")
    public ResponseEntity<ApiResponse<List<AssignmentOperationDto>>> listAssignments(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Interview and assessment assignments loaded",
                assignmentService.listAssignments(auth.getName(), organizationId)));
    }

    @PostMapping("/operations/availability")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER','INTERVIEWER')")
    public ResponseEntity<ApiResponse<List<AvailabilityCheckDto>>> checkAvailability(
            Authentication auth, @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        Object rawEmails = body.get("emails");
        List<String> emails = rawEmails instanceof List<?> l ? l.stream().map(String::valueOf).toList() : List.of();
        Instant requestedAt = body.get("requestedAt") != null ? Instant.parse(body.get("requestedAt").toString()) : null;
        return ResponseEntity.ok(ApiResponse.ok("Availability verified",
                assignmentService.checkAvailability(auth.getName(), orgId, emails, requestedAt)));
    }

    @PostMapping("/operations/schedule-interview")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER','INTERVIEWER')")
    public ResponseEntity<ApiResponse<AssignmentOperationDto>> scheduleInterview(
            Authentication auth, @RequestBody ScheduleAutomatedInterviewRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Panel interview scheduled", assignmentService.schedulePanelInterview(auth.getName(), req)));
    }

    @PostMapping("/operations/assign-assessment")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER','INTERVIEWER')")
    public ResponseEntity<ApiResponse<AssignmentOperationDto>> assignAssessment(
            Authentication auth, @RequestBody AssignAssessmentRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Coding assessment assigned", assignmentService.assignCodingAssessment(auth.getName(), req)));
    }

    @PostMapping("/operations/assignments/{id}/refresh")
    public ResponseEntity<ApiResponse<AssignmentOperationDto>> refreshAssignment(
            Authentication auth, @PathVariable Long id, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Assignment status refreshed",
                assignmentService.refreshStatus(auth.getName(), id, organizationId)));
    }

    // --- 6. Communication Templates & Deliveries ---
    @GetMapping("/templates")
    public ResponseEntity<ApiResponse<List<TemplateDto>>> listTemplates(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Templates loaded",
                communicationService.listTemplates(auth.getName(), organizationId)));
    }

    @PostMapping("/templates")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<TemplateDto>> saveTemplate(
            Authentication auth, @RequestBody SaveTemplateRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Template version saved", communicationService.saveTemplateVersion(auth.getName(), req)));
    }

    @PostMapping("/templates/{id}/preview")
    public ResponseEntity<ApiResponse<Map<String, String>>> previewTemplate(
            Authentication auth, @PathVariable Long id,
            @RequestParam(required = false) Long organizationId,
            @RequestBody(required = false) Map<String, String> variables) {
        return ResponseEntity.ok(ApiResponse.ok("Template preview rendered",
                communicationService.previewTemplate(auth.getName(), id, organizationId, variables)));
    }

    @PostMapping("/templates/dispatch")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<DeliveryDto>> dispatchTemplate(
            Authentication auth, @RequestBody DispatchCommunicationRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Communication dispatch processed",
                communicationService.dispatch(auth.getName(), req)));
    }

    @GetMapping("/deliveries")
    public ResponseEntity<ApiResponse<List<DeliveryDto>>> listDeliveries(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Delivery history loaded",
                communicationService.listDeliveries(auth.getName(), organizationId)));
    }

    @PostMapping("/deliveries/{id}/retry")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<DeliveryDto>> retryDelivery(
            Authentication auth, @PathVariable Long id, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Delivery retried",
                communicationService.retryDelivery(auth.getName(), id, organizationId)));
    }

    // --- 7. SLA & Escalation Engine ---
    @GetMapping("/escalations/policies")
    public ResponseEntity<ApiResponse<List<EscalationPolicyDto>>> listPolicies(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Escalation policies loaded",
                slaService.listPolicies(auth.getName(), organizationId)));
    }

    @PostMapping("/escalations/policies")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<EscalationPolicyDto>> createPolicy(
            Authentication auth, @RequestBody CreateEscalationPolicyRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Escalation policy created", slaService.createPolicy(auth.getName(), req)));
    }

    @GetMapping("/escalations/history")
    public ResponseEntity<ApiResponse<List<EscalationHistoryDto>>> listEscalationHistory(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Escalation history loaded",
                slaService.listHistory(auth.getName(), organizationId)));
    }

    @PostMapping("/escalations/sweep")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<List<EscalationHistoryDto>>> sweepSlas(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("SLA overdue sweep completed",
                slaService.evaluateOverdueSlas(auth.getName(), organizationId)));
    }

    @PostMapping("/escalations/{id}/resolve")
    @PreAuthorize("hasAnyRole('ADMIN','ORG_ADMIN','RECRUITER','HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<EscalationHistoryDto>> resolveEscalation(
            Authentication auth, @PathVariable Long id, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Escalation marked resolved",
                slaService.resolveEscalation(auth.getName(), id, organizationId)));
    }

    // --- 8. Analytics & Audit Trail ---
    @GetMapping("/analytics")
    public ResponseEntity<ApiResponse<WorkflowAnalyticsDto>> analytics(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Workflow analytics loaded",
                analyticsService.getAnalytics(auth.getName(), organizationId)));
    }

    @GetMapping("/audit-events")
    public ResponseEntity<ApiResponse<List<?>>> auditEvents(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Workflow audit trail loaded",
                analyticsService.listAuditEvents(auth.getName(), organizationId)));
    }
}
