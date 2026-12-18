package com.hireflow.ai.repository;

import com.hireflow.ai.entity.InterviewAiAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InterviewAiAnalysisRepository extends JpaRepository<InterviewAiAnalysis, Long> {
    List<InterviewAiAnalysis> findByInterviewIdAndOrganizationIdOrderByCreatedAtDesc(Long interviewId, Long organizationId);
    Optional<InterviewAiAnalysis> findByIdAndOrganizationId(Long id, Long organizationId);
}
