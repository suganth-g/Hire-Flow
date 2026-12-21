package com.hireflow.global.repository;

import com.hireflow.global.entity.TenantRegionPolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface TenantRegionPolicyRepository extends JpaRepository<TenantRegionPolicy, Long> {
    Optional<TenantRegionPolicy> findByOrganizationId(Long organizationId);
}
