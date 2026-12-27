package com.hireflow.workflow.repository;

import com.hireflow.workflow.entity.ApprovalDecision;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ApprovalDecisionRepository extends JpaRepository<ApprovalDecision, Long> {
    List<ApprovalDecision> findByApprovalRequestIdAndOrganizationIdOrderByLevelNumberAscDecidedAtAsc(Long approvalRequestId, Long organizationId);
    List<ApprovalDecision> findByOrganizationIdOrderByDecidedAtDesc(Long organizationId);
}
