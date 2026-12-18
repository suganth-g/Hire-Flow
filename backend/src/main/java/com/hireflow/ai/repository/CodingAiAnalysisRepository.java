package com.hireflow.ai.repository;

import com.hireflow.ai.entity.CodingAiAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CodingAiAnalysisRepository extends JpaRepository<CodingAiAnalysis, Long> {
    List<CodingAiAnalysis> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<CodingAiAnalysis> findByProblemIdOrderByCreatedAtDesc(Long problemId);
}
