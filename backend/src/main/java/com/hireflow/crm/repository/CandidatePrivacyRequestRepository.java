package com.hireflow.crm.repository;

import com.hireflow.crm.entity.CandidatePrivacyRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CandidatePrivacyRequestRepository extends JpaRepository<CandidatePrivacyRequest, Long> {
    List<CandidatePrivacyRequest> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    Optional<CandidatePrivacyRequest> findByIdAndOrganizationId(Long id, Long organizationId);
}
