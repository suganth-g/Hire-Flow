package com.hireflow.workflow.repository;

import com.hireflow.workflow.entity.WorkflowNode;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface WorkflowNodeRepository extends JpaRepository<WorkflowNode, Long> {
    List<WorkflowNode> findByWorkflowVersionIdAndOrganizationIdOrderByStageOrderAscIdAsc(Long workflowVersionId, Long organizationId);
    Optional<WorkflowNode> findByWorkflowVersionIdAndOrganizationIdAndNodeKey(Long workflowVersionId, Long organizationId, String nodeKey);
    void deleteByWorkflowVersionIdAndOrganizationId(Long workflowVersionId, Long organizationId);
}
