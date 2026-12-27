package com.hireflow.workflow.repository;

import com.hireflow.workflow.entity.RecruitmentWorkflow;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface RecruitmentWorkflowRepository extends JpaRepository<RecruitmentWorkflow, Long> {
    List<RecruitmentWorkflow> findByOrganizationIdOrderByUpdatedAtDesc(Long organizationId);
    List<RecruitmentWorkflow> findByOrganizationIdAndStatusOrderByUpdatedAtDesc(Long organizationId, String status);
    Optional<RecruitmentWorkflow> findByIdAndOrganizationId(Long id, Long organizationId);
    Optional<RecruitmentWorkflow> findByOrganizationIdAndSlug(Long organizationId, String slug);
    long countByOrganizationIdAndStatus(Long organizationId, String status);
}
