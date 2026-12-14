package com.hireflow.coding.repository;

import com.hireflow.coding.entity.PlagiarismReport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlagiarismReportRepository extends JpaRepository<PlagiarismReport, Long> {
    List<PlagiarismReport> findAllByOrderBySimilarityScoreDesc();
}
