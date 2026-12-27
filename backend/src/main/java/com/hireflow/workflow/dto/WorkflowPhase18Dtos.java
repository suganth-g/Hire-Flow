package com.hireflow.workflow.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class WorkflowPhase18Dtos {

    private WorkflowPhase18Dtos() {}

    // --- Visual Workflow Builder ---
    public record NodeInput(
            String nodeKey,
            String nodeType,
            String label,
            String description,
            Integer stageOrder,
            Integer positionX,
            Integer positionY,
            List<String> allowedRoles,
            List<ConditionRuleDto> entryConditions,
            List<ConditionRuleDto> exitConditions,
            Map<String, Object> actionConfig,
            Integer slaHours,
            Integer timeoutHours,
            Integer maxRetries,
            Boolean requiresHumanDecision
    ) {}

    public record ConnectionInput(
            String sourceNodeKey,
            String targetNodeKey,
            String conditionLabel,
            ConditionRuleDto conditionRule,
            Integer priorityOrder
    ) {}

    public record ConditionRuleDto(
            String field,
            String operator,
            String value
    ) {}

    public record CreateWorkflowRequest(
            Long organizationId,
            String name,
            String description,
            String category,
            String defaultJobType,
            List<NodeInput> nodes,
            List<ConnectionInput> connections
    ) {}

    public record SaveDraftRequest(
            Long organizationId,
            String name,
            String description,
            String changeNotes,
            List<NodeInput> nodes,
            List<ConnectionInput> connections
    ) {}

    public record PublishWorkflowRequest(
            Long organizationId,
            String changeNotes,
            Boolean activate
    ) {}

    public record WorkflowSummaryDto(
            Long id,
            Long organizationId,
            String name,
            String slug,
            String description,
            String category,
            String status,
            int activeVersion,
            Integer publishedVersion,
            String defaultJobType,
            int stageCount,
            int ruleCount,
            long executionCount,
            String createdByEmail,
            Instant updatedAt
    ) {}

    public record NodeDto(
            Long id,
            String nodeKey,
            String nodeType,
            String label,
            String description,
            int stageOrder,
            int positionX,
            int positionY,
            List<String> allowedRoles,
            String entryConditionsJson,
            String exitConditionsJson,
            String actionConfigJson,
            int slaHours,
            int timeoutHours,
            int maxRetries,
            boolean requiresHumanDecision
    ) {}

    public record ConnectionDto(
            Long id,
            String sourceNodeKey,
            String targetNodeKey,
            String conditionLabel,
            String conditionRuleJson,
            int priorityOrder
    ) {}

    public record VersionDto(
            Long id,
            int versionNumber,
            String status,
            String changeNotes,
            String definitionChecksum,
            boolean valid,
            String validationSummary,
            Instant publishedAt,
            String publishedByEmail,
            List<NodeDto> nodes,
            List<ConnectionDto> connections
    ) {}

    public record WorkflowDetailDto(
            WorkflowSummaryDto summary,
            VersionDto activeDraftOrVersion,
            List<VersionDto> versions,
            ValidationResultDto validation
    ) {}

    public record ValidationResultDto(
            boolean valid,
            List<String> errors,
            List<String> warnings,
            int nodeCount,
            int connectionCount
    ) {}

    // --- Automation Rules ---
    public record SaveRuleRequest(
            Long organizationId,
            Long workflowId,
            String name,
            String ruleCategory,
            String triggerEvent,
            String conditionField,
            String conditionOperator,
            String conditionValue,
            String actionType,
            Map<String, Object> actionConfig,
            Boolean requiresHumanApproval,
            Integer priorityOrder,
            Boolean enabled
    ) {}

    public record WorkflowRuleDto(
            Long id,
            Long organizationId,
            Long workflowId,
            String name,
            String ruleCategory,
            String triggerEvent,
            String conditionField,
            String conditionOperator,
            String conditionValue,
            String actionType,
            String actionConfigJson,
            boolean requiresHumanApproval,
            int priorityOrder,
            boolean enabled,
            Instant updatedAt
    ) {}

    // --- Execution Engine ---
    public record TriggerExecutionRequest(
            Long organizationId,
            Long workflowId,
            Long applicationId,
            Long candidateUserId,
            Long interviewId,
            Long assessmentId,
            String triggerEvent,
            String idempotencyKey,
            Map<String, Object> contextData,
            Boolean simulateFailure,
            Boolean simulateTimeout
    ) {}

    public record ExecutionStepDto(
            Long id,
            String nodeKey,
            String nodeType,
            String nodeLabel,
            int stepOrder,
            String status,
            int attemptCount,
            long durationMs,
            Instant dueAt,
            Instant startedAt,
            Instant completedAt,
            String inputSummary,
            String outputSummary,
            String errorMessage
    ) {}

    public record ExecutionDto(
            Long id,
            Long organizationId,
            Long workflowId,
            String workflowName,
            Long workflowVersionId,
            int versionNumber,
            Long applicationId,
            Long interviewId,
            Long assessmentId,
            String triggerEvent,
            String idempotencyKey,
            String currentNodeKey,
            String status,
            int attemptCount,
            int maxAttempts,
            String lockOwner,
            Instant timeoutAt,
            Instant startedAt,
            Instant completedAt,
            String triggeredByEmail,
            String errorMessage,
            String deadLetterReason,
            boolean deduplicated,
            List<ExecutionStepDto> steps,
            Instant createdAt
    ) {}

    public record ManualDecisionRequest(
            Long organizationId,
            String outcome,
            String notes
    ) {}

    // --- Approvals ---
    public record ApprovalLevelConfig(
            int level,
            String role,
            int slaHours
    ) {}

    public record CreateApprovalWorkflowRequest(
            Long organizationId,
            String name,
            String approvalType,
            String approvalMode,
            List<ApprovalLevelConfig> levels,
            Integer slaHours,
            Boolean allowDelegation,
            Boolean enabled
    ) {}

    public record ApprovalWorkflowDto(
            Long id,
            Long organizationId,
            String name,
            String approvalType,
            String approvalMode,
            List<ApprovalLevelConfig> levels,
            int slaHours,
            boolean allowDelegation,
            boolean enabled,
            Instant updatedAt
    ) {}

    public record CreateApprovalRequestInput(
            Long organizationId,
            Long approvalWorkflowId,
            Long executionId,
            Long applicationId,
            String approvalType,
            String title,
            String description,
            String targetResourceType,
            String targetResourceId
    ) {}

    public record ApprovalDecisionInput(
            Long organizationId,
            String decision,
            String comments,
            String rejectionReason,
            String delegateToEmail
    ) {}

    public record ApprovalDecisionDto(
            Long id,
            int levelNumber,
            String decision,
            String actorEmail,
            String actorRole,
            String delegatedFromEmail,
            String comments,
            String rejectionReason,
            Instant decidedAt
    ) {}

    public record ApprovalRequestDto(
            Long id,
            Long organizationId,
            Long approvalWorkflowId,
            Long executionId,
            Long applicationId,
            String approvalType,
            String title,
            String description,
            String requestedByEmail,
            String targetResourceType,
            String targetResourceId,
            int currentLevel,
            int totalLevels,
            String assignedRole,
            String delegatedToEmail,
            String status,
            Instant dueAt,
            Instant escalatedAt,
            Instant completedAt,
            List<ApprovalDecisionDto> decisions,
            Instant createdAt
    ) {}

    // --- Interview & Assessment Operations ---
    public record ScheduleAutomatedInterviewRequest(
            Long organizationId,
            Long executionId,
            Long applicationId,
            String title,
            String candidateEmail,
            List<String> panelEmails,
            Instant scheduledAt,
            Integer durationMinutes,
            Integer feedbackSlaHours
    ) {}

    public record AssignAssessmentRequest(
            Long organizationId,
            Long executionId,
            Long applicationId,
            Long assessmentId,
            String candidateEmail,
            String evaluatorEmail,
            Integer evaluationSlaHours,
            String notes
    ) {}

    public record AssignmentOperationDto(
            Long id,
            Long organizationId,
            Long executionId,
            Long applicationId,
            String assignmentType,
            Long interviewId,
            Long assessmentId,
            String candidateEmail,
            String panelEmails,
            String evaluatorEmail,
            String status,
            Instant dueAt,
            boolean feedbackSubmitted,
            boolean escalated,
            String notes,
            Instant createdAt
    ) {}

    public record AvailabilityCheckDto(
            String email,
            boolean registeredUser,
            boolean hasAvailabilityWindows,
            boolean hasConflictAtRequestedTime,
            String detail
    ) {}

    // --- Communication Templates ---
    public record SaveTemplateRequest(
            Long organizationId,
            String templateKey,
            String name,
            String channel,
            String category,
            String subjectTemplate,
            String bodyTemplate,
            List<String> allowedVariables
    ) {}

    public record DispatchCommunicationRequest(
            Long organizationId,
            Long templateId,
            String templateKey,
            Long executionId,
            String recipientEmail,
            Map<String, String> variables
    ) {}

    public record TemplateDto(
            Long id,
            Long organizationId,
            String templateKey,
            String name,
            String channel,
            String category,
            String subjectTemplate,
            String bodyTemplate,
            String allowedVariables,
            int version,
            String status,
            Instant updatedAt
    ) {}

    public record DeliveryDto(
            Long id,
            Long organizationId,
            Long templateId,
            Long executionId,
            String channel,
            String recipientEmail,
            String subjectRendered,
            String bodyRendered,
            String status,
            int attemptCount,
            String providerResponse,
            String errorMessage,
            Instant deliveredAt,
            Instant createdAt
    ) {}

    // --- SLA & Escalation ---
    public record CreateEscalationPolicyRequest(
            Long organizationId,
            String name,
            String targetType,
            Integer slaHours,
            Integer reminderIntervalHours,
            String escalateToRole,
            String escalateToEmail,
            String notifyChannels,
            Boolean enabled
    ) {}

    public record EscalationPolicyDto(
            Long id,
            Long organizationId,
            String name,
            String targetType,
            int slaHours,
            int reminderIntervalHours,
            String escalateToRole,
            String escalateToEmail,
            String notifyChannels,
            boolean enabled,
            Instant updatedAt
    ) {}

    public record EscalationHistoryDto(
            Long id,
            Long organizationId,
            Long policyId,
            Long executionId,
            String targetType,
            String targetId,
            String targetLabel,
            Instant dueAt,
            long overdueMinutes,
            String escalatedToEmail,
            String actionTaken,
            String status,
            Instant resolvedAt,
            Instant createdAt
    ) {}

    // --- Analytics ---
    public record StageMetricDto(
            String stageName,
            long totalSteps,
            long completedSteps,
            long pendingOrWaiting,
            long failedSteps,
            double avgDurationMs
    ) {}

    public record WorkflowAnalyticsDto(
            long activeWorkflows,
            long draftWorkflows,
            long totalExecutions,
            long successfulExecutions,
            long failedExecutions,
            long deadLetterExecutions,
            long pendingExecutions,
            double automationFailureRatePercent,
            long pendingApprovals,
            double avgApprovalTurnaroundHours,
            long overdueActionsCount,
            long openEscalationsCount,
            List<StageMetricDto> stageMetrics,
            Map<String, Long> candidateStageCounts,
            List<String> bottlenecks
    ) {}
}
