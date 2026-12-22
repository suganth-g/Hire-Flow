package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.WebhookSubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface WebhookSubscriptionRepository extends JpaRepository<WebhookSubscription, Long> {
    List<WebhookSubscription> findByWebhookEndpointId(Long webhookEndpointId);
    List<WebhookSubscription> findByOrganizationIdAndEventTypeAndEnabledTrue(Long organizationId, String eventType);
    void deleteByWebhookEndpointId(Long webhookEndpointId);
}
