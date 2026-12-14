package com.hireflow.realtime.repository;

import com.hireflow.realtime.entity.InterviewChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InterviewChatMessageRepository extends JpaRepository<InterviewChatMessage, Long> {
    List<InterviewChatMessage> findByInterviewIdOrderByCreatedAtAsc(Long interviewId);
}
