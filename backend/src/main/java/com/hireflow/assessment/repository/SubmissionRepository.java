package com.hireflow.assessment.repository;

import com.hireflow.assessment.entity.Submission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {
    List<Submission> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<Submission> findTop20ByOrderByScoreDescExecutionTimeMsAsc();
}
