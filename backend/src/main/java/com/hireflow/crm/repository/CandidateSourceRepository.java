package com.hireflow.crm.repository;

import com.hireflow.crm.entity.CandidateSource;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CandidateSourceRepository extends JpaRepository<CandidateSource, Long> {
    List<CandidateSource> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<CandidateSource> findByOrganizationIdAndCandidateProfileIdOrderByCreatedAtDesc(Long organizationId, Long candidateProfileId);
}
