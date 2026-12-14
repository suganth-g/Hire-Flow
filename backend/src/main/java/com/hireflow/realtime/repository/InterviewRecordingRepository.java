package com.hireflow.realtime.repository;

import com.hireflow.realtime.entity.InterviewRecording;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InterviewRecordingRepository extends JpaRepository<InterviewRecording, Long> {
    List<InterviewRecording> findByInterviewIdOrderByStartedAtDesc(Long interviewId);
}
