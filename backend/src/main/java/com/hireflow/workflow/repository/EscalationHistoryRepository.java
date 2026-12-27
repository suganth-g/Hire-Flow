package com.hireflow.workflow.repository;

import com.hireflow.workflow.entity.EscalationHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface EscalationHistoryRepository extends JpaRepository<EscalationHistory, Long> {
    List<EscalationHistory> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    Optional<EscalationHistory> findByIdAndOrganizationId(Long id, Long organizationId);
    boolean existsByOrganizationIdAndTargetTypeAndTargetIdAndStatusIn(Long organizationId, String targetType, String targetId, List<String> statuses);
    long countByOrganizationIdAndStatusIn(Long organizationId, List<String> statuses);
}
