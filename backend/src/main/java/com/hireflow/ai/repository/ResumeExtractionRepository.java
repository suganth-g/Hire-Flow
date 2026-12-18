package com.hireflow.ai.repository;

import com.hireflow.ai.entity.ResumeExtraction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ResumeExtractionRepository extends JpaRepository<ResumeExtraction, Long> {
    Optional<ResumeExtraction> findByParseJobId(Long parseJobId);
    Optional<ResumeExtraction> findByParseJobIdAndOrganizationId(Long parseJobId, Long organizationId);
    List<ResumeExtraction> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
}
