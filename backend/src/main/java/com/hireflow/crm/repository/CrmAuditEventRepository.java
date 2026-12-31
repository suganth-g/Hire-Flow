package com.hireflow.crm.repository;

import com.hireflow.crm.entity.CrmAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CrmAuditEventRepository extends JpaRepository<CrmAuditEvent, Long> {
    List<CrmAuditEvent> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
}
