package com.hireflow.crm.repository;

import com.hireflow.crm.entity.CandidateActivity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CandidateActivityRepository extends JpaRepository<CandidateActivity, Long> {
    List<CandidateActivity> findByOrganizationIdAndCandidateProfileIdOrderByOccurredAtDesc(Long organizationId, Long candidateProfileId);
    List<CandidateActivity> findByOrganizationIdOrderByOccurredAtDesc(Long organizationId);
}
