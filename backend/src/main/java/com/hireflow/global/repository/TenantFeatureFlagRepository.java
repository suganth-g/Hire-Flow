package com.hireflow.global.repository;

import com.hireflow.global.entity.TenantFeatureFlag;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface TenantFeatureFlagRepository extends JpaRepository<TenantFeatureFlag, Long> {
    List<TenantFeatureFlag> findByOrganizationIdOrderByFlagKeyAsc(Long organizationId);
    Optional<TenantFeatureFlag> findByOrganizationIdAndFlagKey(Long organizationId, String flagKey);
}
