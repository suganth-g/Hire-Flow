package com.hireflow.workflow.repository;

import com.hireflow.workflow.entity.ApprovalRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ApprovalRequestRepository extends JpaRepository<ApprovalRequest, Long> {
    List<ApprovalRequest> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<ApprovalRequest> findByOrganizationIdAndStatusInOrderByDueAtAscCreatedAtDesc(Long organizationId, List<String> statuses);
    Optional<ApprovalRequest> findByIdAndOrganizationId(Long id, Long organizationId);
    List<ApprovalRequest> findByOrganizationIdAndStatusInAndDueAtBefore(Long organizationId, List<String> statuses, Instant cutoff);
    long countByOrganizationIdAndStatusIn(Long organizationId, List<String> statuses);
}
