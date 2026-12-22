package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.OAuthClient;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface OAuthClientRepository extends JpaRepository<OAuthClient, Long> {
    Optional<OAuthClient> findByClientId(String clientId);
    List<OAuthClient> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<OAuthClient> findByDeveloperAppIdOrderByCreatedAtDesc(Long developerAppId);
}
