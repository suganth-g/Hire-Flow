package com.hireflow.ecosystem.controller;

import com.hireflow.common.dto.ApiResponse;
import com.hireflow.ecosystem.entity.DeveloperAccount;
import com.hireflow.ecosystem.entity.DeveloperApplication;
import com.hireflow.ecosystem.entity.WebhookDelivery;
import com.hireflow.ecosystem.service.DeveloperAndOAuthService;
import com.hireflow.ecosystem.service.DeveloperAndOAuthService.*;
import com.hireflow.ecosystem.service.WebhookEcosystemService;
import com.hireflow.ecosystem.service.WebhookEcosystemService.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Developer Portal, API Keys, OAuth 2.0 Authorization/Token/Revocation,
 * API Usage Analytics, and Webhook Management APIs.
 */
@RestController
public class DeveloperPortalController {

    private final DeveloperAndOAuthService devService;
    private final WebhookEcosystemService webhookService;

    public DeveloperPortalController(
            DeveloperAndOAuthService devService,
            WebhookEcosystemService webhookService) {
        this.devService = devService;
        this.webhookService = webhookService;
    }

    // ---------------------------------------------------------------------
    // Developer Profile & Applications
    // ---------------------------------------------------------------------
    @GetMapping({"/api/developer/profile", "/api/v1/developer/profile"})
    public ResponseEntity<ApiResponse<DeveloperAccount>> getProfile(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(devService.getProfile(auth.getName())));
    }

    @PostMapping({"/api/developer/profile", "/api/v1/developer/profile"})
    public ResponseEntity<ApiResponse<DeveloperAccount>> upsertProfile(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Developer profile saved",
                devService.getOrRegisterProfile(
                        auth.getName(), orgId,
                        (String) body.get("companyName"),
                        (String) body.get("website"),
                        (String) body.get("bio")
                )));
    }

    @GetMapping({"/api/developer/applications", "/api/v1/developer/applications"})
    public ResponseEntity<ApiResponse<List<DeveloperApplication>>> listApps(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok(devService.listApplications(auth.getName(), organizationId)));
    }

    @PostMapping({"/api/developer/applications", "/api/v1/developer/applications"})
    public ResponseEntity<ApiResponse<DeveloperApplication>> createApp(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        List<String> scopes = body.get("scopes") instanceof List<?> list
                ? list.stream().map(String::valueOf).toList() : List.of("jobs:read", "candidates:read");
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Application registered (DRAFT)",
                devService.createApplication(
                        auth.getName(), orgId,
                        (String) body.get("name"),
                        (String) body.get("description"),
                        (String) body.getOrDefault("appType", "OAUTH"),
                        scopes,
                        (String) body.get("homepageUrl"),
                        (String) body.get("webhookUrl")
                )));
    }

    @PostMapping({"/api/developer/applications/{id}/submit", "/api/v1/developer/applications/{id}/submit"})
    public ResponseEntity<ApiResponse<DeveloperApplication>> submitApp(
            Authentication auth, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Submitted for admin review", devService.submitForReview(auth.getName(), id)));
    }

    @PostMapping({"/api/developer/applications/{id}/archive", "/api/v1/developer/applications/{id}/archive"})
    public ResponseEntity<ApiResponse<DeveloperApplication>> archiveApp(
            Authentication auth, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Application archived", devService.archiveApplication(auth.getName(), id)));
    }

    // ---------------------------------------------------------------------
    // Scoped API Keys
    // ---------------------------------------------------------------------
    @GetMapping({"/api/developer/api-keys", "/api/v1/developer/api-keys"})
    public ResponseEntity<ApiResponse<List<ApiKeyViewDto>>> listApiKeys(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok(devService.listApiKeys(auth.getName(), organizationId)));
    }

    @PostMapping({"/api/developer/api-keys", "/api/v1/developer/api-keys"})
    public ResponseEntity<ApiResponse<ApiKeyCreatedDto>> createApiKey(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        Long appId = body.get("developerAppId") instanceof Number n ? n.longValue() : null;
        List<String> scopes = body.get("scopes") instanceof List<?> list
                ? list.stream().map(String::valueOf).toList() : List.of("jobs:read");
        boolean sandbox = Boolean.TRUE.equals(body.get("sandbox"));
        int rpm = body.get("rateLimitPerMinute") instanceof Number n ? n.intValue() : 120;
        Integer expDays = body.get("expiresInDays") instanceof Number n ? n.intValue() : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                "API key created (copy secret now; it will not be shown again)",
                devService.createApiKey(auth.getName(), orgId, appId, (String) body.get("name"), scopes, sandbox, rpm, expDays)));
    }

    @DeleteMapping({"/api/developer/api-keys/{id}", "/api/v1/developer/api-keys/{id}"})
    public ResponseEntity<ApiResponse<Void>> revokeApiKey(Authentication auth, @PathVariable Long id) {
        devService.revokeApiKey(auth.getName(), id);
        return ResponseEntity.ok(ApiResponse.ok("API key revoked", null));
    }

    @GetMapping({"/api/developer/api-usage", "/api/v1/developer/api-usage"})
    public ResponseEntity<ApiResponse<Map<String, Object>>> apiUsage(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok(devService.getUsageAnalytics(auth.getName(), organizationId)));
    }

    // ---------------------------------------------------------------------
    // OAuth 2.0 Client Management & Flows
    // ---------------------------------------------------------------------
    @GetMapping({"/api/developer/oauth-clients", "/api/v1/developer/oauth-clients"})
    public ResponseEntity<ApiResponse<List<OAuthClientViewDto>>> listOAuthClients(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok(devService.listOAuthClients(auth.getName(), organizationId)));
    }

    @PostMapping({"/api/developer/oauth-clients", "/api/v1/developer/oauth-clients"})
    public ResponseEntity<ApiResponse<OAuthClientCreatedDto>> registerOAuthClient(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        Long appId = body.get("developerAppId") instanceof Number n ? n.longValue() : null;
        List<String> redirects = body.get("redirectUris") instanceof List<?> list
                ? list.stream().map(String::valueOf).toList() : List.of();
        List<String> scopes = body.get("allowedScopes") instanceof List<?> list
                ? list.stream().map(String::valueOf).toList() : List.of("jobs:read");
        boolean pkce = !Boolean.FALSE.equals(body.get("pkceRequired"));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                "OAuth 2.0 client created (copy secret now)",
                devService.registerOAuthClient(auth.getName(), orgId, appId, (String) body.get("clientName"), redirects, scopes, pkce)));
    }

    @PostMapping({"/api/oauth/authorize", "/api/v1/oauth/authorize"})
    public ResponseEntity<ApiResponse<AuthorizeResponseDto>> authorizeOAuth(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        List<String> scopes = body.get("scopes") instanceof List<?> list
                ? list.stream().map(String::valueOf).toList() : List.of();
        return ResponseEntity.ok(ApiResponse.ok("Authorization code issued",
                devService.authorizeClient(
                        auth.getName(), orgId,
                        (String) body.get("clientId"),
                        (String) body.get("redirectUri"),
                        scopes,
                        (String) body.get("state"),
                        (String) body.get("codeChallenge"),
                        (String) body.getOrDefault("codeChallengeMethod", "S256"),
                        !Boolean.FALSE.equals(body.get("approve"))
                )));
    }

    @PostMapping({"/api/oauth/token", "/api/v1/oauth/token"})
    public ResponseEntity<ApiResponse<OAuthTokenResponseDto>> tokenOAuth(@RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(ApiResponse.ok("Token issued",
                devService.exchangeToken(
                        (String) body.get("grantType"),
                        (String) body.get("clientId"),
                        (String) body.get("clientSecret"),
                        (String) body.get("code"),
                        (String) body.get("redirectUri"),
                        (String) body.get("codeVerifier"),
                        (String) body.get("refreshToken")
                )));
    }

    @PostMapping({"/api/oauth/revoke", "/api/v1/oauth/revoke"})
    public ResponseEntity<ApiResponse<Void>> revokeOAuth(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        String actor = auth != null ? auth.getName() : String.valueOf(body.getOrDefault("clientId", "oauth-client"));
        devService.revokeToken(actor, orgId, (String) body.get("refreshToken"), (String) body.get("jti"));
        return ResponseEntity.ok(ApiResponse.ok("Token revoked", null));
    }

    // ---------------------------------------------------------------------
    // Webhooks
    // ---------------------------------------------------------------------
    @GetMapping({"/api/developer/webhooks", "/api/v1/developer/webhooks"})
    public ResponseEntity<ApiResponse<List<WebhookViewDto>>> listWebhooks(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok(webhookService.listEndpoints(auth.getName(), organizationId)));
    }

    @PostMapping({"/api/developer/webhooks", "/api/v1/developer/webhooks"})
    public ResponseEntity<ApiResponse<WebhookCreatedDto>> registerWebhook(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        Long appId = body.get("developerAppId") instanceof Number n ? n.longValue() : null;
        List<String> events = body.get("events") instanceof List<?> list
                ? list.stream().map(String::valueOf).toList() : List.of();
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                "Webhook registered (copy signing secret now)",
                webhookService.registerEndpoint(auth.getName(), orgId, appId, (String) body.get("url"), events, (String) body.get("description"))));
    }

    @PutMapping({"/api/developer/webhooks/{id}/toggle", "/api/v1/developer/webhooks/{id}/toggle"})
    public ResponseEntity<ApiResponse<WebhookViewDto>> toggleWebhook(
            Authentication auth, @PathVariable Long id, @RequestBody Map<String, Object> body) {
        boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
        return ResponseEntity.ok(ApiResponse.ok("Webhook updated", webhookService.toggleEndpoint(auth.getName(), id, enabled)));
    }

    @GetMapping({"/api/developer/webhooks/{id}/deliveries", "/api/v1/developer/webhooks/{id}/deliveries"})
    public ResponseEntity<ApiResponse<List<WebhookDelivery>>> webhookDeliveries(
            Authentication auth, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(webhookService.listDeliveries(auth.getName(), id)));
    }

    @PostMapping({"/api/developer/webhooks/{id}/test", "/api/v1/developer/webhooks/{id}/test"})
    public ResponseEntity<ApiResponse<WebhookDelivery>> testWebhook(
            Authentication auth, @PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        String eventType = body != null ? (String) body.get("eventType") : "job.updated";
        String payload = body != null ? (String) body.get("payloadJson") : null;
        String eventId = body != null ? (String) body.get("eventId") : null;
        return ResponseEntity.ok(ApiResponse.ok("Webhook delivery executed",
                webhookService.dispatchToEndpoint(auth.getName(), id, eventType, payload, eventId)));
    }

    @PostMapping({"/api/developer/webhooks/deliveries/{deliveryId}/replay", "/api/v1/developer/webhooks/deliveries/{deliveryId}/replay"})
    public ResponseEntity<ApiResponse<WebhookDelivery>> replayWebhook(
            Authentication auth, @PathVariable Long deliveryId) {
        return ResponseEntity.ok(ApiResponse.ok("Webhook delivery replayed", webhookService.replayDelivery(auth.getName(), deliveryId)));
    }
}
