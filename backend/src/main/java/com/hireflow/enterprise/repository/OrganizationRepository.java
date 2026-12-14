package com.hireflow.enterprise.repository;

import com.hireflow.enterprise.entity.Organization;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganizationRepository extends JpaRepository<Organization, Long> {
}
