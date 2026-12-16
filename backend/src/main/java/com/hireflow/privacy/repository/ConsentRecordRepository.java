package com.hireflow.privacy.repository;

import com.hireflow.privacy.entity.ConsentRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConsentRecordRepository extends JpaRepository<ConsentRecord, Long> {
    List<ConsentRecord> findByUserIdOrderByCreatedAtDesc(Long userId);
}
