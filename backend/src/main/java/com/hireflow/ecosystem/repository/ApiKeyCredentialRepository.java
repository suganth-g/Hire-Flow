package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.ApiKeyCredential;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ApiKeyCredentialRepository extends JpaRepository<ApiKeyCredential, Long> {
    Optional<ApiKeyCredential> findByKeyHashAndRevokedFalse(String keyHash);
    List<ApiKeyCredential> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<ApiKeyCredential> findByDeveloperAppIdOrderByCreatedAtDesc(Long developerAppId);
}
