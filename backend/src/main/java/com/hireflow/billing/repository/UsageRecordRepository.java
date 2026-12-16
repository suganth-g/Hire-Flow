package com.hireflow.billing.repository;

import com.hireflow.billing.entity.UsageRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UsageRecordRepository extends JpaRepository<UsageRecord, Long> {
    Optional<UsageRecord> findByOrganizationIdAndPeriodMonth(Long organizationId, String periodMonth);
}
