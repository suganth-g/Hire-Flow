package com.hireflow.ai.repository;

import com.hireflow.ai.entity.AiCodeAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AiCodeAnalysisRepository extends JpaRepository<AiCodeAnalysis, Long> {
    Optional<AiCodeAnalysis> findBySubmissionId(Long submissionId);
}
