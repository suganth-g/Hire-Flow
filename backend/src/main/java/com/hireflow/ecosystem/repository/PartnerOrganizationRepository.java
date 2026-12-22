package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.PartnerOrganization;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PartnerOrganizationRepository extends JpaRepository<PartnerOrganization, Long> {
    Optional<PartnerOrganization> findBySlug(String slug);
    List<PartnerOrganization> findAllByOrderByCreatedAtDesc();
}
