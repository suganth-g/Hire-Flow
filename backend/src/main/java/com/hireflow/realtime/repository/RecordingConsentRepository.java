package com.hireflow.realtime.repository;

import com.hireflow.realtime.entity.RecordingConsent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RecordingConsentRepository extends JpaRepository<RecordingConsent, Long> {
    List<RecordingConsent> findByInterviewId(Long interviewId);
    Optional<RecordingConsent> findByInterviewIdAndUserId(Long interviewId, Long userId);
}
