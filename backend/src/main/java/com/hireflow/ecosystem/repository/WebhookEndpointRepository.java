package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.WebhookEndpointEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface WebhookEndpointRepository extends JpaRepository<WebhookEndpointEntity, Long> {
    List<WebhookEndpointEntity> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<WebhookEndpointEntity> findByOrganizationIdAndEnabledTrue(Long organizationId);
}
