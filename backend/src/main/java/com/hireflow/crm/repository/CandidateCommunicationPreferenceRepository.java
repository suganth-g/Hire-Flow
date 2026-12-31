package com.hireflow.crm.repository;

import com.hireflow.crm.entity.CandidateCommunicationPreference;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface CandidateCommunicationPreferenceRepository extends JpaRepository<CandidateCommunicationPreference, Long> {
    Optional<CandidateCommunicationPreference> findByOrganizationIdAndCandidateProfileId(Long organizationId, Long candidateProfileId);
}
