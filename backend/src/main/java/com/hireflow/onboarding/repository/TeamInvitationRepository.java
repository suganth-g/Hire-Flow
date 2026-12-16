package com.hireflow.onboarding.repository;

import com.hireflow.onboarding.entity.TeamInvitation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TeamInvitationRepository extends JpaRepository<TeamInvitation, Long> {
    Optional<TeamInvitation> findByToken(String token);
    List<TeamInvitation> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    boolean existsByOrganizationIdAndEmailIgnoreCaseAndStatus(Long organizationId, String email, String status);
    long countByOrganizationId(Long organizationId);
}
