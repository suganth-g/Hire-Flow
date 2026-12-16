package com.hireflow.billing.controller;

import com.hireflow.billing.service.SubscriptionService;
import com.hireflow.billing.service.SubscriptionService.*;
import com.hireflow.common.dto.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/billing")
public class BillingController {

    private final SubscriptionService subscriptionService;

    public BillingController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @PostMapping("/checkout")
    public ResponseEntity<ApiResponse<CheckoutResultDto>> checkout(
            Authentication auth,
            @RequestBody CheckoutRequest request) {
        CheckoutResultDto result = subscriptionService.initiateCheckout(auth.getName(), request);
        return ResponseEntity.ok(ApiResponse.ok(result.message(), result));
    }

    @GetMapping("/invoices")
    public ResponseEntity<ApiResponse<List<InvoiceDto>>> listInvoices(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok(subscriptionService.listInvoices(auth.getName(), organizationId)));
    }

    @GetMapping("/transactions")
    public ResponseEntity<ApiResponse<List<TransactionDto>>> listTransactions(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok(subscriptionService.listTransactions(auth.getName(), organizationId)));
    }

    @PostMapping("/webhooks")
    public ResponseEntity<ApiResponse<WebhookProcessResult>> webhook(
            @RequestBody String rawPayload,
            @RequestHeader(value = "Stripe-Signature", required = false) String signature) {
        WebhookProcessResult result = subscriptionService.handleWebhook(rawPayload, signature);
        return ResponseEntity.ok(ApiResponse.ok("Webhook processed", result));
    }
}
