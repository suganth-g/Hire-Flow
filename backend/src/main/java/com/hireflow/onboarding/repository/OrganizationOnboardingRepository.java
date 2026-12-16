package com.hireflow.onboarding.repository;

import com.hireflow.onboarding.entity.OrganizationOnboarding;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrganizationOnboardingRepository extends JpaRepository<OrganizationOnboarding, Long> {
    Optional<OrganizationOnboarding> findByOrganizationId(Long organizationId);
}
