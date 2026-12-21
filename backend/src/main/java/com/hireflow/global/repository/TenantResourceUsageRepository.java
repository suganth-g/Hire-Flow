package com.hireflow.global.repository;

import com.hireflow.global.entity.TenantResourceUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface TenantResourceUsageRepository extends JpaRepository<TenantResourceUsage, Long> {
    Optional<TenantResourceUsage> findByOrganizationIdAndMetricWindow(Long organizationId, String metricWindow);
    List<TenantResourceUsage> findTop100ByOrderByRecordedAtDesc();
    List<TenantResourceUsage> findByOrganizationIdOrderByRecordedAtDesc(Long organizationId);
}
