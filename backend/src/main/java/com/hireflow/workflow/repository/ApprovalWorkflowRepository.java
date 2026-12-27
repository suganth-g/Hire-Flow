package com.hireflow.workflow.repository;

import com.hireflow.workflow.entity.ApprovalWorkflow;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ApprovalWorkflowRepository extends JpaRepository<ApprovalWorkflow, Long> {
    List<ApprovalWorkflow> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<ApprovalWorkflow> findByOrganizationIdAndApprovalTypeAndEnabledTrue(Long organizationId, String approvalType);
    Optional<ApprovalWorkflow> findByIdAndOrganizationId(Long id, Long organizationId);
}
