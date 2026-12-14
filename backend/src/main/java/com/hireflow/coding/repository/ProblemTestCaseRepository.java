package com.hireflow.coding.repository;

import com.hireflow.coding.entity.ProblemTestCase;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProblemTestCaseRepository extends JpaRepository<ProblemTestCase, Long> {
    List<ProblemTestCase> findByProblemId(Long problemId);
    List<ProblemTestCase> findByProblemIdAndIsPublicTrue(Long problemId);
}
