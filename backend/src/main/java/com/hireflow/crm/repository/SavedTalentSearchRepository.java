package com.hireflow.crm.repository;

import com.hireflow.crm.entity.SavedTalentSearch;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SavedTalentSearchRepository extends JpaRepository<SavedTalentSearch, Long> {
    List<SavedTalentSearch> findByOrganizationIdOrderByUpdatedAtDesc(Long organizationId);
    Optional<SavedTalentSearch> findByIdAndOrganizationId(Long id, Long organizationId);
}
