package com.hireflow.analytics.repository;

import com.hireflow.analytics.entity.RecommendationRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RecommendationRecordRepository extends JpaRepository<RecommendationRecord, Long> {
    List<RecommendationRecord> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<RecommendationRecord> findByIdAndUserId(Long id, Long userId);
}
