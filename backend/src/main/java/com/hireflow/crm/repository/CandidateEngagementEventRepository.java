package com.hireflow.crm.repository;

import com.hireflow.crm.entity.CandidateEngagementEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CandidateEngagementEventRepository extends JpaRepository<CandidateEngagementEvent, Long> {
    List<CandidateEngagementEvent> findByOrganizationIdAndCandidateProfileIdOrderByOccurredAtDesc(Long organizationId, Long candidateProfileId);
    List<CandidateEngagementEvent> findByOrganizationIdOrderByOccurredAtDesc(Long organizationId);
}
