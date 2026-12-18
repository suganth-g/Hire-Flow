package com.hireflow.ai.repository;

import com.hireflow.ai.entity.CopilotConversation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CopilotConversationRepository extends JpaRepository<CopilotConversation, Long> {
    List<CopilotConversation> findByOrganizationIdAndUserIdOrderByCreatedAtDesc(Long organizationId, Long userId);
}
