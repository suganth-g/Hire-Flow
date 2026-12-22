package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.WebhookDelivery;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface WebhookDeliveryRepository extends JpaRepository<WebhookDelivery, Long> {
    Optional<WebhookDelivery> findByEventId(String eventId);
    List<WebhookDelivery> findTop50ByWebhookEndpointIdOrderByCreatedAtDesc(Long webhookEndpointId);
    List<WebhookDelivery> findTop100ByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<WebhookDelivery> findTop100ByOrderByCreatedAtDesc();
    List<WebhookDelivery> findByStatusAndNextRetryAtBefore(String status, Instant now);
}
