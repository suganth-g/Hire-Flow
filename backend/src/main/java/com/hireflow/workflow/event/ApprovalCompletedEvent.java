package com.hireflow.workflow.event;

public record ApprovalCompletedEvent(
        Long organizationId,
        Long executionId,
        Long approvalRequestId,
        boolean approved,
        String actorEmail,
        String commentOrReason
) {}
