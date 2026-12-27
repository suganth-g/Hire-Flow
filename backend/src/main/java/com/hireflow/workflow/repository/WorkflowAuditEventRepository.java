package com.hireflow.workflow.repository;

import com.hireflow.workflow.entity.WorkflowAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface WorkflowAuditEventRepository extends JpaRepository<WorkflowAuditEvent, Long> {
    List<WorkflowAuditEvent> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
}
