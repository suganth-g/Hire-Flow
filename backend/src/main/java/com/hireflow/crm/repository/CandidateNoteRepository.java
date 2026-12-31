package com.hireflow.crm.repository;

import com.hireflow.crm.entity.CandidateNote;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CandidateNoteRepository extends JpaRepository<CandidateNote, Long> {
    List<CandidateNote> findByOrganizationIdAndCandidateProfileIdOrderByCreatedAtDesc(Long organizationId, Long candidateProfileId);
}
