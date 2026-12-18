package com.hireflow.ai.repository;

import com.hireflow.ai.entity.ResumeParseJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ResumeParseJobRepository extends JpaRepository<ResumeParseJob, Long> {
    List<ResumeParseJob> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    Optional<ResumeParseJob> findFirstByOrganizationIdAndSha256HashOrderByCreatedAtAsc(Long organizationId, String sha256Hash);
    Optional<ResumeParseJob> findByIdAndOrganizationId(Long id, Long organizationId);
}
