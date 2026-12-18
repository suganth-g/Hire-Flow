package com.hireflow.ai.repository;

import com.hireflow.ai.entity.AiExecution;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface AiExecutionRepository extends JpaRepository<AiExecution, Long> {
    List<AiExecution> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<AiExecution> findAllByOrderByCreatedAtDesc();
    long countByOrganizationIdAndCreatedAtAfter(Long organizationId, Instant since);
    List<AiExecution> findByOrganizationIdAndCreatedAtAfter(Long organizationId, Instant since);
}
