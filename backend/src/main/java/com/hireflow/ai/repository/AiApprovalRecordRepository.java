package com.hireflow.ai.repository;

import com.hireflow.ai.entity.AiApprovalRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AiApprovalRecordRepository extends JpaRepository<AiApprovalRecord, Long> {
    List<AiApprovalRecord> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<AiApprovalRecord> findAllByOrderByCreatedAtDesc();
}
