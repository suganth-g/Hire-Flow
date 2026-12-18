package com.hireflow.ai.repository;

import com.hireflow.ai.entity.AiEvaluationRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AiEvaluationRecordRepository extends JpaRepository<AiEvaluationRecord, Long> {
    List<AiEvaluationRecord> findAllByOrderByCreatedAtDesc();
    List<AiEvaluationRecord> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
}
