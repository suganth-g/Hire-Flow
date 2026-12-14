package com.hireflow.coding.repository;

import com.hireflow.coding.entity.SubmissionTestResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SubmissionTestResultRepository extends JpaRepository<SubmissionTestResult, Long> {
    List<SubmissionTestResult> findBySubmissionId(Long submissionId);
}
