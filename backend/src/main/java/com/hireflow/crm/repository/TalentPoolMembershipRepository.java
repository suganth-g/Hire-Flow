package com.hireflow.crm.repository;

import com.hireflow.crm.entity.TalentPoolMembership;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface TalentPoolMembershipRepository extends JpaRepository<TalentPoolMembership, Long> {
    List<TalentPoolMembership> findByOrganizationIdAndPoolIdOrderByCreatedAtDesc(Long organizationId, Long poolId);
    List<TalentPoolMembership> findByOrganizationIdAndCandidateProfileId(Long organizationId, Long candidateProfileId);
    Optional<TalentPoolMembership> findByPoolIdAndCandidateProfileId(Long poolId, Long candidateProfileId);
    void deleteByPoolIdAndCandidateProfileIdAndOrganizationId(Long poolId, Long candidateProfileId, Long organizationId);
    long countByPoolId(Long poolId);
}
