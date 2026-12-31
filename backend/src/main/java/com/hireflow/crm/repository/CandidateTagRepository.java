package com.hireflow.crm.repository;

import com.hireflow.crm.entity.CandidateTag;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CandidateTagRepository extends JpaRepository<CandidateTag, Long> {
    List<CandidateTag> findByOrganizationIdAndCandidateProfileIdOrderByTagNameAsc(Long organizationId, Long candidateProfileId);
    Optional<CandidateTag> findByCandidateProfileIdAndTagNameIgnoreCase(Long candidateProfileId, String tagName);
    List<CandidateTag> findByOrganizationId(Long organizationId);
}
