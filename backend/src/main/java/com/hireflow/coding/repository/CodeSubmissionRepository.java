package com.hireflow.coding.repository;

import com.hireflow.coding.entity.CodeSubmission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CodeSubmissionRepository extends JpaRepository<CodeSubmission, Long> {
    List<CodeSubmission> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<CodeSubmission> findByUserIdAndProblemIdOrderByCreatedAtDesc(Long userId, Long problemId);
    List<CodeSubmission> findByProblemIdOrderByCreatedAtDesc(Long problemId);
}
