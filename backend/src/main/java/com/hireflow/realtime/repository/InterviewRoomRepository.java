package com.hireflow.realtime.repository;

import com.hireflow.realtime.entity.InterviewRoom;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface InterviewRoomRepository extends JpaRepository<InterviewRoom, Long> {
    Optional<InterviewRoom> findByRoomCode(String roomCode);
    Optional<InterviewRoom> findByInterviewId(Long interviewId);
}
