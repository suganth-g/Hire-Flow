package com.hireflow.crm.repository;

import com.hireflow.crm.entity.CrmRecruiterTask;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CrmRecruiterTaskRepository extends JpaRepository<CrmRecruiterTask, Long> {
    List<CrmRecruiterTask> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<CrmRecruiterTask> findByOrganizationIdAndAssignedToEmailOrderByDueAtAscCreatedAtDesc(Long organizationId, String assignedToEmail);
    Optional<CrmRecruiterTask> findByIdAndOrganizationId(Long id, Long organizationId);
    List<CrmRecruiterTask> findByStatusAndReminderSentFalseAndDueAtBefore(String status, Instant cutoff);
}
