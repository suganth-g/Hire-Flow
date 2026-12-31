package com.hireflow.crm.repository;

import com.hireflow.crm.entity.RecruitmentCampaign;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface RecruitmentCampaignRepository extends JpaRepository<RecruitmentCampaign, Long> {
    List<RecruitmentCampaign> findByOrganizationIdOrderByUpdatedAtDesc(Long organizationId);
    Optional<RecruitmentCampaign> findByIdAndOrganizationId(Long id, Long organizationId);
}
