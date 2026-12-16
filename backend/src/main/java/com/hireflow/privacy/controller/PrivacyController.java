package com.hireflow.privacy.controller;

import com.hireflow.common.dto.ApiResponse;
import com.hireflow.privacy.service.PrivacyGovernanceService;
import com.hireflow.privacy.service.PrivacyGovernanceService.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/privacy")
public class PrivacyController {

    private final PrivacyGovernanceService privacyService;

    public PrivacyController(PrivacyGovernanceService privacyService) {
        this.privacyService = privacyService;
    }

    @GetMapping("/consents")
    public ResponseEntity<ApiResponse<List<ConsentDto>>> listConsents(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(privacyService.listConsents(auth.getName())));
    }

    @PostMapping("/consents")
    public ResponseEntity<ApiResponse<ConsentDto>> recordConsent(
            Authentication auth,
            @Valid @RequestBody RecordConsentRequest request,
            HttpServletRequest httpRequest) {
        String ip = httpRequest.getRemoteAddr();
        String ua = httpRequest.getHeader("User-Agent");
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Consent recorded", privacyService.recordConsent(auth.getName(), request, ip, ua)));
    }

    @GetMapping("/export-requests")
    public ResponseEntity<ApiResponse<List<DataExportDto>>> listExports(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(privacyService.listExportRequests(auth.getName())));
    }

    @PostMapping("/export-requests")
    public ResponseEntity<ApiResponse<DataExportDto>> createExport(
            Authentication auth,
            @RequestBody(required = false) CreateExportRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Data export prepared", privacyService.createExportRequest(auth.getName(), request)));
    }

    @GetMapping("/export-requests/{id}/download")
    public ResponseEntity<byte[]> downloadExport(
            Authentication auth,
            @PathVariable Long id,
            @RequestParam(required = false) String reason) {
        String content = privacyService.downloadExport(auth.getName(), id, reason);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"hireflow-data-export-" + id + ".json\"")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.APPLICATION_JSON)
                .body(content.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/deletion-requests")
    public ResponseEntity<ApiResponse<List<DataDeletionDto>>> listDeletions(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(privacyService.listDeletionRequests(auth.getName())));
    }

    @PostMapping("/deletion-requests")
    public ResponseEntity<ApiResponse<DataDeletionDto>> requestDeletion(
            Authentication auth,
            @Valid @RequestBody CreateDeletionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Deletion request recorded", privacyService.createDeletionRequest(auth.getName(), request)));
    }

    @PostMapping("/deletion-requests/{id}/execute")
    public ResponseEntity<ApiResponse<DataDeletionDto>> executeDeletion(
            Authentication auth,
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Account deletion processed", privacyService.executeDeletion(auth.getName(), id)));
    }

    @GetMapping("/retention")
    public ResponseEntity<ApiResponse<RetentionSettingsDto>> getRetention(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok(privacyService.getRetentionSettings(auth.getName(), organizationId)));
    }

    @PutMapping("/retention")
    public ResponseEntity<ApiResponse<RetentionSettingsDto>> updateRetention(
            Authentication auth,
            @RequestBody UpdateRetentionRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Retention settings updated", privacyService.updateRetentionSettings(auth.getName(), request)));
    }

    @GetMapping("/access-history")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> accessHistory(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(privacyService.getAccessHistory(auth.getName())));
    }
}
