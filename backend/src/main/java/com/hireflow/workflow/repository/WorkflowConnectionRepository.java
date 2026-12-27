package com.hireflow.workflow.repository;

import com.hireflow.workflow.entity.WorkflowConnection;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface WorkflowConnectionRepository extends JpaRepository<WorkflowConnection, Long> {
    List<WorkflowConnection> findByWorkflowVersionIdAndOrganizationIdOrderByPriorityOrderAscIdAsc(Long workflowVersionId, Long organizationId);
    void deleteByWorkflowVersionIdAndOrganizationId(Long workflowVersionId, Long organizationId);
}
