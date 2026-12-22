package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.DeveloperApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface DeveloperApplicationRepository extends JpaRepository<DeveloperApplication, Long> {
    List<DeveloperApplication> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<DeveloperApplication> findByDeveloperAccountIdOrderByCreatedAtDesc(Long developerAccountId);
    List<DeveloperApplication> findAllByOrderByCreatedAtDesc();
    Optional<DeveloperApplication> findBySlug(String slug);
}
