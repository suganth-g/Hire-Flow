package com.hireflow.ai.repository;

import com.hireflow.ai.entity.WorkflowAutomation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorkflowAutomationRepository extends JpaRepository<WorkflowAutomation, Long> {
    List<WorkflowAutomation> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<WorkflowAutomation> findByOrganizationIdAndTriggerEventAndEnabledTrue(Long organizationId, String triggerEvent);
    Optional<WorkflowAutomation> findByIdAndOrganizationId(Long id, Long organizationId);
}
