package com.hireflow.crm.repository;

import com.hireflow.crm.entity.CampaignMembership;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CampaignMembershipRepository extends JpaRepository<CampaignMembership, Long> {
    List<CampaignMembership> findByOrganizationIdAndCampaignIdOrderByCreatedAtDesc(Long organizationId, Long campaignId);
    Optional<CampaignMembership> findByCampaignIdAndCandidateProfileId(Long campaignId, Long candidateProfileId);
    long countByCampaignId(Long campaignId);
}
