package com.hireflow.workflow.repository;

import com.hireflow.workflow.entity.WorkflowExecutionRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface WorkflowExecutionRecordRepository extends JpaRepository<WorkflowExecutionRecord, Long> {
    List<WorkflowExecutionRecord> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<WorkflowExecutionRecord> findByOrganizationIdAndStatusOrderByCreatedAtDesc(Long organizationId, String status);
    Optional<WorkflowExecutionRecord> findByIdAndOrganizationId(Long id, Long organizationId);
    Optional<WorkflowExecutionRecord> findByIdempotencyKey(String idempotencyKey);
    long countByOrganizationId(Long organizationId);
    long countByOrganizationIdAndStatus(Long organizationId, String status);
}
