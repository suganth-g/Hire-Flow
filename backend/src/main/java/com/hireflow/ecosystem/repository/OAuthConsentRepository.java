package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.OAuthConsent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface OAuthConsentRepository extends JpaRepository<OAuthConsent, Long> {
    Optional<OAuthConsent> findByClientIdAndUserIdAndOrganizationId(String clientId, Long userId, Long organizationId);
    List<OAuthConsent> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
}
