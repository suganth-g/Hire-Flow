package com.hireflow.onboarding.controller;

import com.hireflow.common.dto.ApiResponse;
import com.hireflow.onboarding.service.OnboardingService;
import com.hireflow.onboarding.service.OnboardingService.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/onboarding")
public class OnboardingController {

    private final OnboardingService onboardingService;

    public OnboardingController(OnboardingService onboardingService) {
        this.onboardingService = onboardingService;
    }

    @PostMapping("/register-organization")
    public ResponseEntity<ApiResponse<OnboardingStatusDto>> registerOrganization(
            Authentication auth,
            @Valid @RequestBody RegisterOrgRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Organization registered", onboardingService.registerOrganization(auth.getName(), request)));
    }

    @GetMapping("/status")
    public ResponseEntity<ApiResponse<OnboardingStatusDto>> getStatus(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok(onboardingService.getStatus(auth.getName(), organizationId)));
    }

    @PutMapping("/settings")
    public ResponseEntity<ApiResponse<OnboardingStatusDto>> updateSettings(
            Authentication auth,
            @RequestBody UpdateOnboardingSettingsRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Onboarding settings updated", onboardingService.updateSettings(auth.getName(), request)));
    }

    @PostMapping("/complete")
    public ResponseEntity<ApiResponse<OnboardingStatusDto>> complete(
            Authentication auth,
            @RequestBody(required = false) Map<String, Object> body) {
        Long orgId = body != null && body.get("organizationId") instanceof Number n ? n.longValue() : null;
        return ResponseEntity.ok(ApiResponse.ok("Onboarding completed", onboardingService.completeOnboarding(auth.getName(), orgId)));
    }

    @GetMapping("/members")
    public ResponseEntity<ApiResponse<List<MemberDto>>> members(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok(onboardingService.listMembers(auth.getName(), organizationId)));
    }

    @GetMapping("/invitations")
    public ResponseEntity<ApiResponse<List<InvitationDto>>> invitations(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok(onboardingService.listInvitations(auth.getName(), organizationId)));
    }

    @PostMapping("/invitations")
    public ResponseEntity<ApiResponse<InvitationDto>> invite(
            Authentication auth,
            @Valid @RequestBody InviteRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Invitation sent", onboardingService.createInvitation(auth.getName(), request)));
    }

    @PostMapping("/invitations/{token}/accept")
    public ResponseEntity<ApiResponse<MemberDto>> accept(
            Authentication auth,
            @PathVariable String token) {
        return ResponseEntity.ok(ApiResponse.ok("Invitation accepted", onboardingService.acceptInvitation(auth.getName(), token)));
    }

    @DeleteMapping("/invitations/{id}")
    public ResponseEntity<ApiResponse<Void>> revoke(Authentication auth, @PathVariable Long id) {
        onboardingService.revokeInvitation(auth.getName(), id);
        return ResponseEntity.ok(ApiResponse.ok("Invitation revoked", null));
    }
}
