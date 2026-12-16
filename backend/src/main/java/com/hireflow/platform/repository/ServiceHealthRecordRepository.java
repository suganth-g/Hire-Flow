package com.hireflow.platform.repository;

import com.hireflow.platform.entity.ServiceHealthRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ServiceHealthRecordRepository extends JpaRepository<ServiceHealthRecord, Long> {
    List<ServiceHealthRecord> findTop30ByOrderByCheckedAtDesc();
}
