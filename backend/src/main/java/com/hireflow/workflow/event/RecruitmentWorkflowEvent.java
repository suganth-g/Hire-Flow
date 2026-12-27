package com.hireflow.workflow.event;

import java.util.Map;

public record RecruitmentWorkflowEvent(
        Long organizationId,
        Long applicationId,
        Long candidateUserId,
        Long interviewId,
        Long assessmentId,
        String actorEmail,
        String triggerEvent,
        String idempotencyKey,
        Map<String, Object> contextData
) {}
