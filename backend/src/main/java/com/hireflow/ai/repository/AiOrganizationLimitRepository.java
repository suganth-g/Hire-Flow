package com.hireflow.ai.repository;

import com.hireflow.ai.entity.AiOrganizationLimit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AiOrganizationLimitRepository extends JpaRepository<AiOrganizationLimit, Long> {
    Optional<AiOrganizationLimit> findByOrganizationId(Long organizationId);
}
