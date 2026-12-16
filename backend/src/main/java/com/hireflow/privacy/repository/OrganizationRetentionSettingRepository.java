package com.hireflow.privacy.repository;

import com.hireflow.privacy.entity.OrganizationRetentionSetting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrganizationRetentionSettingRepository extends JpaRepository<OrganizationRetentionSetting, Long> {
    Optional<OrganizationRetentionSetting> findByOrganizationId(Long organizationId);
}
