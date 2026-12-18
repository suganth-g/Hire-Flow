package com.hireflow.ai.repository;

import com.hireflow.ai.entity.SemanticSearchHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SemanticSearchHistoryRepository extends JpaRepository<SemanticSearchHistory, Long> {
    List<SemanticSearchHistory> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
}
