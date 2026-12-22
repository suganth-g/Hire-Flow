package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.IntegrationAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface IntegrationAuditEventRepository extends JpaRepository<IntegrationAuditEvent, Long> {
    List<IntegrationAuditEvent> findTop100ByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<IntegrationAuditEvent> findTop100ByOrderByCreatedAtDesc();
}
