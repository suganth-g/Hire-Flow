package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.IntegrationInstallation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface IntegrationInstallationRepository extends JpaRepository<IntegrationInstallation, Long> {
    Optional<IntegrationInstallation> findByOrganizationIdAndCatalogItemId(Long organizationId, Long catalogItemId);
    List<IntegrationInstallation> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
}
