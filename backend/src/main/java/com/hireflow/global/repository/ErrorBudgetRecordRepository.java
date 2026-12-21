package com.hireflow.global.repository;

import com.hireflow.global.entity.ErrorBudgetRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ErrorBudgetRecordRepository extends JpaRepository<ErrorBudgetRecord, Long> {
    Optional<ErrorBudgetRecord> findBySloIdAndPeriodKey(Long sloId, String periodKey);
    List<ErrorBudgetRecord> findAllByOrderByCalculatedAtDesc();
}
