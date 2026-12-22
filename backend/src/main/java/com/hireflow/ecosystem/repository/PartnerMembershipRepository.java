package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.PartnerMembership;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PartnerMembershipRepository extends JpaRepository<PartnerMembership, Long> {
    List<PartnerMembership> findByUserIdAndStatus(Long userId, String status);
    Optional<PartnerMembership> findByPartnerOrgIdAndUserId(Long partnerOrgId, Long userId);
}
