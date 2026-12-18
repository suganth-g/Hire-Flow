package com.hireflow.ai.repository;

import com.hireflow.ai.entity.AiGovernanceEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AiGovernanceEventRepository extends JpaRepository<AiGovernanceEvent, Long> {
    List<AiGovernanceEvent> findAllByOrderByCreatedAtDesc();
    List<AiGovernanceEvent> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
}
