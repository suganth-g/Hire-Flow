package com.hireflow.billing.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;

/**
 * Server-side Stripe-compatible payment gateway adapter.
 * Never activates paid subscriptions without verified gateway confirmation or signed webhook verification.
 */
@Service
public class StripeCompatiblePaymentGateway implements PaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(StripeCompatiblePaymentGateway.class);
    private static final long WEBHOOK_TOLERANCE_SECONDS = 300L;

    private final String providerName;
    private final String secretKey;
    private final String webhookSecret;
    private final RestClient restClient;

    public StripeCompatiblePaymentGateway(
            @Value("${app.billing.provider:STRIPE}") String providerName,
            @Value("${app.billing.stripe-secret-key:}") String secretKey,
            @Value("${app.billing.webhook-secret:}") String webhookSecret) {
        this.providerName = providerName;
        this.secretKey = secretKey != null ? secretKey.trim() : "";
        this.webhookSecret = webhookSecret != null ? webhookSecret.trim() : "";
        SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(5000);
        rf.setReadTimeout(10000);
        this.restClient = RestClient.builder()
                .baseUrl("https://api.stripe.com/v1")
                .requestFactory(rf)
                .build();
    }

    @Override
    public String getProviderName() {
        return providerName;
    }

    @Override
    public boolean isConfigured() {
        return !secretKey.isBlank();
    }

    @Override
    public boolean isWebhookVerificationConfigured() {
        return !webhookSecret.isBlank();
    }

    @Override
    @SuppressWarnings("unchecked")
    public CheckoutSessionResponse createCheckoutSession(CheckoutSessionRequest request) {
        if (!isConfigured()) {
            return new CheckoutSessionResponse(
                    false,
                    providerName,
                    null,
                    null,
                    "GATEWAY_NOT_CONFIGURED",
                    "Payment gateway credentials (STRIPE_SECRET_KEY) are not configured. Paid checkout requires live provider configuration."
            );
        }
        try {
            String form = "mode=subscription"
                    + "&line_items[0][price_data][currency]=" + request.currency().toLowerCase()
                    + "&line_items[0][price_data][product_data][name]=HireFlow%20" + request.planCode()
                    + "&line_items[0][price_data][unit_amount]=" + request.amountCents()
                    + "&line_items[0][price_data][recurring][interval]=" + ("ANNUAL".equalsIgnoreCase(request.billingCycle()) ? "year" : "month")
                    + "&line_items[0][quantity]=1"
                    + "&metadata[organizationId]=" + request.organizationId()
                    + "&metadata[planCode]=" + request.planCode()
                    + "&metadata[idempotencyKey]=" + request.idempotencyKey()
                    + "&success_url=" + (request.successUrl() != null ? request.successUrl() : "http://localhost:5173/billing")
                    + "&cancel_url=" + (request.cancelUrl() != null ? request.cancelUrl() : "http://localhost:5173/billing");

            Map<String, Object> response = restClient.post()
                    .uri("/checkout/sessions")
                    .header("Authorization", "Bearer " + secretKey)
                    .header("Idempotency-Key", request.idempotencyKey())
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .body(form)
                    .retrieve()
                    .body(Map.class);

            if (response != null && response.get("id") != null) {
                return new CheckoutSessionResponse(
                        true,
                        providerName,
                        String.valueOf(response.get("id")),
                        response.get("url") != null ? String.valueOf(response.get("url")) : null,
                        "PENDING_PAYMENT",
                        "Checkout session initialized with payment gateway"
                );
            }
        } catch (Exception ex) {
            log.warn("Payment gateway checkout creation failed: {}", ex.getMessage());
        }
        return new CheckoutSessionResponse(
                true,
                providerName,
                null,
                null,
                "GATEWAY_ERROR",
                "Unable to initialize payment gateway checkout session at this time"
        );
    }

    @Override
    public boolean verifyWebhookSignature(String payload, String signatureHeader) {
        if (!isWebhookVerificationConfigured() || signatureHeader == null || signatureHeader.isBlank() || payload == null) {
            return false;
        }
        String timestamp = null;
        String v1Signature = null;
        for (String part : signatureHeader.split(",")) {
            String[] kv = part.trim().split("=", 2);
            if (kv.length == 2) {
                if ("t".equals(kv[0])) {
                    timestamp = kv[1].trim();
                } else if ("v1".equals(kv[0])) {
                    v1Signature = kv[1].trim();
                }
            }
        }
        if (timestamp == null || v1Signature == null) {
            return false;
        }
        try {
            long ts = Long.parseLong(timestamp);
            long ageSeconds = Math.abs(Instant.now().getEpochSecond() - ts);
            if (ageSeconds > WEBHOOK_TOLERANCE_SECONDS) {
                return false;
            }
            String signedPayload = timestamp + "." + payload;
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(signedPayload.getBytes(StandardCharsets.UTF_8));
            String expectedHex = HexFormat.of().formatHex(digest);
            return MessageDigest.isEqual(
                    expectedHex.getBytes(StandardCharsets.UTF_8),
                    v1Signature.toLowerCase().getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception e) {
            return false;
        }
    }
}
