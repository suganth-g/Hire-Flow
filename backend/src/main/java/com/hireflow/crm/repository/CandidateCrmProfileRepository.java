package com.hireflow.crm.repository;

import com.hireflow.crm.entity.CandidateCrmProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CandidateCrmProfileRepository extends JpaRepository<CandidateCrmProfile, Long> {
    Page<CandidateCrmProfile> findByOrganizationId(Long organizationId, Pageable pageable);
    Page<CandidateCrmProfile> findByOrganizationIdAndEngagementStatus(Long organizationId, String engagementStatus, Pageable pageable);
    List<CandidateCrmProfile> findByOrganizationIdOrderByUpdatedAtDesc(Long organizationId);
    Optional<CandidateCrmProfile> findByIdAndOrganizationId(Long id, Long organizationId);
    Optional<CandidateCrmProfile> findByOrganizationIdAndNormalizedEmail(Long organizationId, String normalizedEmail);
    List<CandidateCrmProfile> findByOrganizationIdAndNormalizedPhone(Long organizationId, String normalizedPhone);
    long countByOrganizationId(Long organizationId);
    long countByOrganizationIdAndEngagementStatus(Long organizationId, String engagementStatus);
}
