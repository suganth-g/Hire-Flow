package com.hireflow.crm.repository;

import com.hireflow.crm.entity.TalentPool;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface TalentPoolRepository extends JpaRepository<TalentPool, Long> {
    List<TalentPool> findByOrganizationIdOrderByUpdatedAtDesc(Long organizationId);
    Optional<TalentPool> findByIdAndOrganizationId(Long id, Long organizationId);
}
