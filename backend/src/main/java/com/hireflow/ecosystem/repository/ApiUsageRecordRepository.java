package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.ApiUsageRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ApiUsageRecordRepository extends JpaRepository<ApiUsageRecord, Long> {
    List<ApiUsageRecord> findTop100ByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<ApiUsageRecord> findTop100ByOrderByCreatedAtDesc();
    long countByOrganizationId(Long organizationId);
    long countByOrganizationIdAndStatusCodeGreaterThanEqual(Long organizationId, int statusCode);
}
