package com.hireflow.realtime.repository;

import com.hireflow.realtime.entity.CollaborativeSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CollaborativeSessionRepository extends JpaRepository<CollaborativeSession, Long> {
    Optional<CollaborativeSession> findByInterviewId(Long interviewId);
}
