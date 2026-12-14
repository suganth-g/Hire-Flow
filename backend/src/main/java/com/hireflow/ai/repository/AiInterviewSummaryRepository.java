package com.hireflow.ai.repository;

import com.hireflow.ai.entity.AiInterviewSummary;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AiInterviewSummaryRepository extends JpaRepository<AiInterviewSummary, Long> {
    List<AiInterviewSummary> findByInterviewIdOrderByVersionDesc(Long interviewId);
}
