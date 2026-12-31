package com.hireflow.crm.repository;

import com.hireflow.crm.entity.TalentRediscoveryResult;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface TalentRediscoveryResultRepository extends JpaRepository<TalentRediscoveryResult, Long> {
    List<TalentRediscoveryResult> findByOrganizationIdOrderByRelevanceScoreDescUpdatedAtDesc(Long organizationId);
    List<TalentRediscoveryResult> findByOrganizationIdAndJobIdOrderByRelevanceScoreDesc(Long organizationId, Long jobId);
    Optional<TalentRediscoveryResult> findByIdAndOrganizationId(Long id, Long organizationId);
}
