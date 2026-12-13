package com.hireflow.interview.repository;

import com.hireflow.interview.entity.InterviewFeedback;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InterviewFeedbackRepository extends JpaRepository<InterviewFeedback, Long> {
    List<InterviewFeedback> findByInterviewIdOrderByCreatedAtDesc(Long interviewId);
}
