package com.hireflow.crm.repository;

import com.hireflow.crm.entity.CandidateConsentRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CandidateConsentRecordRepository extends JpaRepository<CandidateConsentRecord, Long> {
    List<CandidateConsentRecord> findByOrganizationIdAndCandidateProfileIdOrderByRecordedAtDesc(Long organizationId, Long candidateProfileId);
}
