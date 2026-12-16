package com.hireflow.billing.repository;

import com.hireflow.billing.entity.PaymentTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {
    Optional<PaymentTransaction> findByIdempotencyKey(String idempotencyKey);
    Optional<PaymentTransaction> findByWebhookEventId(String webhookEventId);
    List<PaymentTransaction> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
}
