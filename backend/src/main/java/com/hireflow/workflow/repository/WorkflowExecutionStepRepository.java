package com.hireflow.workflow.repository;

import com.hireflow.workflow.entity.WorkflowExecutionStep;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;

public interface WorkflowExecutionStepRepository extends JpaRepository<WorkflowExecutionStep, Long> {
    List<WorkflowExecutionStep> findByExecutionIdAndOrganizationIdOrderByStepOrderAscIdAsc(Long executionId, Long organizationId);
    List<WorkflowExecutionStep> findByOrganizationIdAndStatusInAndDueAtBefore(Long organizationId, List<String> statuses, Instant cutoff);
    List<WorkflowExecutionStep> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
}
