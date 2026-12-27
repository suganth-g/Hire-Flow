package com.hireflow.workflow.repository;

import com.hireflow.workflow.entity.WorkflowRule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface WorkflowRuleRepository extends JpaRepository<WorkflowRule, Long> {
    List<WorkflowRule> findByOrganizationIdOrderByPriorityOrderAscCreatedAtDesc(Long organizationId);
    List<WorkflowRule> findByOrganizationIdAndTriggerEventAndEnabledTrueOrderByPriorityOrderAsc(Long organizationId, String triggerEvent);
    Optional<WorkflowRule> findByIdAndOrganizationId(Long id, Long organizationId);
}
