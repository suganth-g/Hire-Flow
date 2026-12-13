package com.hireflow.interview.repository;

import com.hireflow.interview.entity.InterviewParticipant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InterviewParticipantRepository extends JpaRepository<InterviewParticipant, Long> {
    List<InterviewParticipant> findByInterviewId(Long interviewId);
}
