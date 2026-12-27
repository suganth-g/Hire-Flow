package com.hireflow.workflow.repository;

import com.hireflow.workflow.entity.InterviewAssessmentAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface InterviewAssessmentAssignmentRepository extends JpaRepository<InterviewAssessmentAssignment, Long> {
    List<InterviewAssessmentAssignment> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    Optional<InterviewAssessmentAssignment> findByIdAndOrganizationId(Long id, Long organizationId);
    List<InterviewAssessmentAssignment> findByOrganizationIdAndStatusInAndDueAtBefore(Long organizationId, List<String> statuses, Instant cutoff);
}
