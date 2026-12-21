package com.hireflow.global.repository;

import com.hireflow.global.entity.PerformanceTestRun;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PerformanceTestRunRepository extends JpaRepository<PerformanceTestRun, Long> {
    List<PerformanceTestRun> findAllByOrderByCreatedAtDesc();
}
