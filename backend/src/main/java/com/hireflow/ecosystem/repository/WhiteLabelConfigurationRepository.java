package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.WhiteLabelConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface WhiteLabelConfigurationRepository extends JpaRepository<WhiteLabelConfiguration, Long> {
    List<WhiteLabelConfiguration> findByOrganizationIdOrderByVersionDesc(Long organizationId);
    Optional<WhiteLabelConfiguration> findFirstByOrganizationIdAndStatusOrderByVersionDesc(Long organizationId, String status);
    Optional<WhiteLabelConfiguration> findByIdAndOrganizationId(Long id, Long organizationId);
}
