package com.hireflow.enterprise.repository;

import com.hireflow.enterprise.entity.OrganizationMembership;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrganizationMembershipRepository extends JpaRepository<OrganizationMembership, Long> {
    List<OrganizationMembership> findByUserIdAndStatusOrderByJoinedAtAsc(Long userId, String status);
    List<OrganizationMembership> findByOrganizationIdOrderByJoinedAtAsc(Long organizationId);
    Optional<OrganizationMembership> findByOrganizationIdAndUserId(Long organizationId, Long userId);
    boolean existsByOrganizationIdAndUserIdAndStatus(Long organizationId, Long userId, String status);
    long countByOrganizationIdAndStatus(Long organizationId, String status);
    long countByStatus(String status);
}
