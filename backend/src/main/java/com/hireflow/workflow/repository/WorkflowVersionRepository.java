package com.hireflow.workflow.repository;

import com.hireflow.workflow.entity.WorkflowVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface WorkflowVersionRepository extends JpaRepository<WorkflowVersion, Long> {
    List<WorkflowVersion> findByWorkflowIdAndOrganizationIdOrderByVersionNumberDesc(Long workflowId, Long organizationId);
    Optional<WorkflowVersion> findByIdAndOrganizationId(Long id, Long organizationId);
    Optional<WorkflowVersion> findByWorkflowIdAndOrganizationIdAndVersionNumber(Long workflowId, Long organizationId, int versionNumber);
    Optional<WorkflowVersion> findFirstByWorkflowIdAndOrganizationIdAndStatusOrderByVersionNumberDesc(Long workflowId, Long organizationId, String status);
}
