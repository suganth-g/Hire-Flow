package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.SsoConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface SsoConfigurationRepository extends JpaRepository<SsoConfiguration, Long> {
    Optional<SsoConfiguration> findByOrganizationId(Long organizationId);
    Optional<SsoConfiguration> findByVerifiedDomainIgnoreCase(String domain);
}
