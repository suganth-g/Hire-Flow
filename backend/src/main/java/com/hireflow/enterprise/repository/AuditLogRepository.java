package com.hireflow.enterprise.repository;

import com.hireflow.enterprise.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    List<AuditLog> findTop50ByOrderByCreatedAtDesc();
    List<AuditLog> findTop50ByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<AuditLog> findTop50ByActorEmailOrderByCreatedAtDesc(String actorEmail);
}
