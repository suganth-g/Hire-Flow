package com.hireflow.ai.repository;

import com.hireflow.ai.entity.CandidateJobMatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CandidateJobMatchRepository extends JpaRepository<CandidateJobMatch, Long> {
    List<CandidateJobMatch> findByOrganizationIdAndJobIdOrderByMatchScoreDesc(Long organizationId, Long jobId);
    List<CandidateJobMatch> findByOrganizationIdOrderByMatchScoreDesc(Long organizationId);
    Optional<CandidateJobMatch> findByIdAndOrganizationId(Long id, Long organizationId);
}
