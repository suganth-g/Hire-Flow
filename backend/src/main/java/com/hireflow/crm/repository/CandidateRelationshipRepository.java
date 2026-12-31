package com.hireflow.crm.repository;

import com.hireflow.crm.entity.CandidateRelationship;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CandidateRelationshipRepository extends JpaRepository<CandidateRelationship, Long> {
    List<CandidateRelationship> findByOrganizationIdAndCandidateProfileIdOrderByCreatedAtDesc(Long organizationId, Long candidateProfileId);
    Optional<CandidateRelationship> findByCandidateProfileIdAndRelatedResourceTypeAndRelatedResourceId(Long candidateProfileId, String type, Long resourceId);
}
