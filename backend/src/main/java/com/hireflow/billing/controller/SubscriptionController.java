package com.hireflow.billing.controller;

import com.hireflow.billing.service.SubscriptionService;
import com.hireflow.billing.service.SubscriptionService.*;
import com.hireflow.common.dto.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/subscriptions")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    public SubscriptionController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @GetMapping("/plans")
    public ResponseEntity<ApiResponse<List<PlanDto>>> listPlans() {
        return ResponseEntity.ok(ApiResponse.ok(subscriptionService.listPlans()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/plans/{code}")
    public ResponseEntity<ApiResponse<PlanDto>> updatePlan(
            Authentication auth,
            @PathVariable String code,
            @RequestBody UpdatePlanRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Plan updated", subscriptionService.updatePlan(auth.getName(), code, request)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<SubscriptionDto>> getSubscription(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok(subscriptionService.getCurrentSubscription(auth.getName(), organizationId)));
    }

    @PostMapping("/trial")
    public ResponseEntity<ApiResponse<SubscriptionDto>> startTrial(
            Authentication auth,
            @RequestBody(required = false) Map<String, Object> body) {
        Long orgId = body != null && body.get("organizationId") instanceof Number n ? n.longValue() : null;
        String planCode = body != null && body.get("planCode") != null ? body.get("planCode").toString() : "PROFESSIONAL";
        return ResponseEntity.ok(ApiResponse.ok("Free trial started", subscriptionService.startTrial(auth.getName(), orgId, planCode)));
    }

    @GetMapping("/usage")
    public ResponseEntity<ApiResponse<UsageSummaryDto>> getUsage(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok(subscriptionService.getUsage(auth.getName(), organizationId)));
    }

    @PostMapping("/cancel")
    public ResponseEntity<ApiResponse<SubscriptionDto>> cancel(
            Authentication auth,
            @RequestBody(required = false) Map<String, Object> body) {
        Long orgId = body != null && body.get("organizationId") instanceof Number n ? n.longValue() : null;
        boolean immediate = body != null && Boolean.TRUE.equals(body.get("immediate"));
        return ResponseEntity.ok(ApiResponse.ok("Subscription cancellation recorded", subscriptionService.cancelSubscription(auth.getName(), orgId, immediate)));
    }
}
