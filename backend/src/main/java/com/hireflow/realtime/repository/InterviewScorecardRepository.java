package com.hireflow.realtime.repository;

import com.hireflow.realtime.entity.InterviewScorecard;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InterviewScorecardRepository extends JpaRepository<InterviewScorecard, Long> {
    List<InterviewScorecard> findByInterviewIdOrderByCreatedAtDesc(Long interviewId);
}
