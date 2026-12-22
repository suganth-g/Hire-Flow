package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.CustomDomain;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CustomDomainRepository extends JpaRepository<CustomDomain, Long> {
    List<CustomDomain> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    Optional<CustomDomain> findByIdAndOrganizationId(Long id, Long organizationId);
    Optional<CustomDomain> findByDomainNameIgnoreCase(String domainName);
}
