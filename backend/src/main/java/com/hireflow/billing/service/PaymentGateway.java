package com.hireflow.billing.service;

public interface PaymentGateway {

    record CheckoutSessionRequest(
            Long organizationId,
            String organizationName,
            String planCode,
            String billingCycle,
            int amountCents,
            String currency,
            String idempotencyKey,
            String successUrl,
            String cancelUrl
    ) {}

    record CheckoutSessionResponse(
            boolean gatewayConfigured,
            String provider,
            String providerSessionId,
            String checkoutUrl,
            String status,
            String message
    ) {}

    String getProviderName();
    boolean isConfigured();
    boolean isWebhookVerificationConfigured();
    CheckoutSessionResponse createCheckoutSession(CheckoutSessionRequest request);
    boolean verifyWebhookSignature(String payload, String signatureHeader);
}
