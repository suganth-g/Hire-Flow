package com.hireflow.ai.repository;

import com.hireflow.ai.entity.InterviewAiPreparation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface InterviewAiPreparationRepository extends JpaRepository<InterviewAiPreparation, Long> {
    Optional<InterviewAiPreparation> findTopByInterviewIdAndOrganizationIdOrderByCreatedAtDesc(Long interviewId, Long organizationId);
    Optional<InterviewAiPreparation> findByIdAndOrganizationId(Long id, Long organizationId);
}
