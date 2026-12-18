package com.hireflow.ai.repository;

import com.hireflow.ai.entity.WorkflowExecution;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorkflowExecutionRepository extends JpaRepository<WorkflowExecution, Long> {
    List<WorkflowExecution> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    Optional<WorkflowExecution> findByIdempotencyKey(String idempotencyKey);
    Optional<WorkflowExecution> findByIdAndOrganizationId(Long id, Long organizationId);
}
