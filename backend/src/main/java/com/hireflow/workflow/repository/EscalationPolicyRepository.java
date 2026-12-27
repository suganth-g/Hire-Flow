package com.hireflow.workflow.repository;

import com.hireflow.workflow.entity.EscalationPolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface EscalationPolicyRepository extends JpaRepository<EscalationPolicy, Long> {
    List<EscalationPolicy> findByOrganizationIdOrderByTargetTypeAscCreatedAtDesc(Long organizationId);
    List<EscalationPolicy> findByOrganizationIdAndTargetTypeAndEnabledTrue(Long organizationId, String targetType);
    Optional<EscalationPolicy> findByIdAndOrganizationId(Long id, Long organizationId);
}
