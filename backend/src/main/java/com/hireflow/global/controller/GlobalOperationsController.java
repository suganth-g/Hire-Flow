package com.hireflow.global.controller;

import com.hireflow.common.dto.ApiResponse;
import com.hireflow.common.exception.ApiException;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.global.entity.*;
import com.hireflow.global.repository.TenantResourceUsageRepository;
import com.hireflow.global.service.*;
import com.hireflow.global.service.DisasterRecoveryService.DrStatusDto;
import com.hireflow.global.service.GlobalAiQueueService.AiQueueSummaryDto;
import com.hireflow.global.service.GlobalObservabilityAndSloService.DatabaseDiagnosticsDto;
import com.hireflow.global.service.GlobalObservabilityAndSloService.SloStatusDto;
import com.hireflow.global.service.GlobalRegionService.*;
import com.hireflow.global.service.LocalizationService.LocalizedCurrencyDto;
import com.hireflow.global.service.LocalizationService.LocalizedTimestampDto;
import com.hireflow.global.service.ResilienceRegistry.BreakerSnapshotDto;
import com.hireflow.global.service.SecureStorageService.SignedUrlDto;
import com.hireflow.global.service.SecureStorageService.StorageSummaryDto;
import com.hireflow.global.service.TenantCacheService.CacheStatsDto;
import com.hireflow.platform.service.PlatformMetricsRegistry;
import com.hireflow.platform.service.PlatformMonitoringService;
import com.hireflow.realtime.service.LiveKitTokenService;
import com.hireflow.realtime.ws.InterviewRoomWebSocketHandler;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

/**
 * Phase 13 Global Operations, Multi-Tenancy, Observability, SLO, DR, Storage,
 * AI Queue, Interview Infrastructure, and Localization APIs.
 */
@RestController
@RequestMapping("/api/v1/global")
public class GlobalOperationsController {

    public record GlobalPlatformOverviewDto(
            String localRegion,
            String overallHealth,
            int activeRegions,
            int plannedRegions,
            long totalRequests,
            double errorRatePercent,
            double avgLatencyMs,
            long p95LatencyMs,
            long p99LatencyMs,
            String cacheMode,
            long aiPendingQueueDepth,
            int activeInterviewWsConnections,
            int activeInterviewRooms,
            boolean drRestoreVerified,
            List<BreakerSnapshotDto> circuitBreakers,
            Instant generatedAt
    ) {}

    public record InterviewInfraDto(
            String localRegion,
            String defaultLiveKitUrl,
            int activeWebSocketConnections,
            int activeInterviewRooms,
            long totalReconnectsRecorded,
            List<RegionDto> regions,
            Instant checkedAt
    ) {}

    public record TrafficAnalyticsDto(
            long totalRequests,
            long clientErrors4xx,
            long serverErrors5xx,
            double errorRatePercent,
            double averageLatencyMs,
            long p95LatencyMs,
            long p99LatencyMs,
            List<CapacityMetric> capacityHistory,
            List<PlatformMetricsRegistry.ErrorTraceDto> recentErrors
    ) {}

    private final GlobalRegionService regionService;
    private final GlobalObservabilityAndSloService observabilityService;
    private final TenantCacheService cacheService;
    private final ResilienceRegistry resilienceRegistry;
    private final GlobalAiQueueService aiQueueService;
    private final SecureStorageService storageService;
    private final DisasterRecoveryService drService;
    private final LocalizationService localizationService;
    private final PlatformMonitoringService monitoringService;
    private final PlatformMetricsRegistry metricsRegistry;
    private final InterviewRoomWebSocketHandler wsHandler;
    private final LiveKitTokenService liveKitTokenService;
    private final TenantAccessService tenantAccess;
    private final TenantResourceUsageRepository tenantUsageRepo;

    public GlobalOperationsController(
            GlobalRegionService regionService,
            GlobalObservabilityAndSloService observabilityService,
            TenantCacheService cacheService,
            ResilienceRegistry resilienceRegistry,
            GlobalAiQueueService aiQueueService,
            SecureStorageService storageService,
            DisasterRecoveryService drService,
            LocalizationService localizationService,
            PlatformMonitoringService monitoringService,
            PlatformMetricsRegistry metricsRegistry,
            InterviewRoomWebSocketHandler wsHandler,
            LiveKitTokenService liveKitTokenService,
            TenantAccessService tenantAccess,
            TenantResourceUsageRepository tenantUsageRepo) {
        this.regionService = regionService;
        this.observabilityService = observabilityService;
        this.cacheService = cacheService;
        this.resilienceRegistry = resilienceRegistry;
        this.aiQueueService = aiQueueService;
        this.storageService = storageService;
        this.drService = drService;
        this.localizationService = localizationService;
        this.monitoringService = monitoringService;
        this.metricsRegistry = metricsRegistry;
        this.wsHandler = wsHandler;
        this.liveKitTokenService = liveKitTokenService;
        this.tenantAccess = tenantAccess;
        this.tenantUsageRepo = tenantUsageRepo;
    }

    // 1. Global Platform Overview
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<GlobalPlatformOverviewDto>> overview() {
        var health = monitoringService.checkAllServices(false);
        var regions = regionService.listRegions();
        int active = (int) regions.stream().filter(r -> "ACTIVE".equalsIgnoreCase(r.deploymentStatus()) && r.enabled()).count();
        int planned = (int) regions.stream().filter(r -> !"ACTIVE".equalsIgnoreCase(r.deploymentStatus())).count();
        var cache = cacheService.getStats();
        var dr = drService.getStatus();
        return ResponseEntity.ok(ApiResponse.ok(new GlobalPlatformOverviewDto(
                regionService.getLocalRegionCode(),
                health.overallStatus(),
                active,
                planned,
                metricsRegistry.getTotalRequests(),
                metricsRegistry.getErrorRatePercent(),
                metricsRegistry.getAverageLatencyMs(),
                metricsRegistry.getP95LatencyMs(),
                metricsRegistry.getP99LatencyMs(),
                cache.mode(),
                aiQueueService.getPendingDepth(),
                wsHandler.getActiveConnectionCount(),
                wsHandler.getActiveRoomCount(),
                dr.restoreDrillVerified(),
                resilienceRegistry.listAllSnapshots(),
                Instant.now()
        )));
    }

    // 2. Regional Infrastructure & Routing
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/regions")
    public ResponseEntity<ApiResponse<Map<String, Object>>> listRegionsAndRouting() {
        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "localRegion", regionService.getLocalRegionCode(),
                "regions", regionService.listRegions(),
                "routingPolicy", regionService.getRoutingPolicy()
        )));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/regions/{regionCode}")
    public ResponseEntity<ApiResponse<RegionDto>> updateRegion(
            @PathVariable String regionCode,
            @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(ApiResponse.ok("Region updated", regionService.updateRegionEndpoints(
                regionCode,
                (String) body.get("apiEndpoint"),
                (String) body.get("livekitEndpoint"),
                (String) body.get("turnEndpoint"),
                (String) body.get("storageBucket"),
                (String) body.get("redisEndpoint"),
                (String) body.get("dbReplicaEndpoint"),
                (String) body.get("deploymentStatus"),
                body.get("enabled") instanceof Boolean b ? b : null
        )));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/routing-policy")
    public ResponseEntity<ApiResponse<RegionalRoutingPolicy>> updateRoutingPolicy(@RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(ApiResponse.ok("Routing policy updated", regionService.updateRoutingPolicy(
                String.valueOf(body.getOrDefault("strategy", "RESIDENCY_THEN_LATENCY")),
                String.valueOf(body.getOrDefault("primaryRegion", "us-east-1")),
                String.valueOf(body.getOrDefault("fallbackRegion", "us-east-1")),
                Boolean.TRUE.equals(body.get("allowCrossRegionFailover")),
                body.get("healthCheckIntervalSeconds") instanceof Number n ? n.intValue() : 30,
                body.get("maxErrorRateThreshold") instanceof Number n ? n.doubleValue() : 5.0
        )));
    }

    // 3. Regional Service Health
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/regions/health")
    public ResponseEntity<ApiResponse<List<RegionalServiceHealth>>> regionalHealth(
            @RequestParam(defaultValue = "false") boolean probe) {
        List<RegionalServiceHealth> data = probe
                ? regionService.probeAndRecordRegionalHealth()
                : regionService.listRecentRegionalHealth();
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    // 4. Database Performance
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/database/diagnostics")
    public ResponseEntity<ApiResponse<DatabaseDiagnosticsDto>> databaseDiagnostics() {
        return ResponseEntity.ok(ApiResponse.ok(observabilityService.getDatabaseDiagnostics()));
    }

    // 5. Redis / Distributed Cache Monitoring
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/cache/stats")
    public ResponseEntity<ApiResponse<CacheStatsDto>> cacheStats() {
        return ResponseEntity.ok(ApiResponse.ok(cacheService.getStats()));
    }

    // 6. Resilience / Circuit Breakers
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/resilience/breakers")
    public ResponseEntity<ApiResponse<List<BreakerSnapshotDto>>> circuitBreakers() {
        return ResponseEntity.ok(ApiResponse.ok(resilienceRegistry.listAllSnapshots()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/resilience/breakers/{dependency}/reset")
    public ResponseEntity<ApiResponse<BreakerSnapshotDto>> resetBreaker(@PathVariable String dependency) {
        resilienceRegistry.reset(dependency.toUpperCase(Locale.ROOT));
        return ResponseEntity.ok(ApiResponse.ok("Circuit breaker reset", resilienceRegistry.getSnapshot(dependency.toUpperCase(Locale.ROOT))));
    }

    // 7. Traffic & API Analytics + Capacity Snapshot
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/traffic/analytics")
    public ResponseEntity<ApiResponse<TrafficAnalyticsDto>> trafficAnalytics() {
        return ResponseEntity.ok(ApiResponse.ok(new TrafficAnalyticsDto(
                metricsRegistry.getTotalRequests(),
                metricsRegistry.getClientErrors(),
                metricsRegistry.getServerErrors(),
                metricsRegistry.getErrorRatePercent(),
                metricsRegistry.getAverageLatencyMs(),
                metricsRegistry.getP95LatencyMs(),
                metricsRegistry.getP99LatencyMs(),
                observabilityService.listRecentCapacity(),
                metricsRegistry.getRecentErrors()
        )));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/capacity/snapshot")
    public ResponseEntity<ApiResponse<CapacityMetric>> captureCapacity() {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Capacity snapshot recorded", observabilityService.captureCapacitySnapshot()));
    }

    // 8. AI Workload Monitoring & Queue
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/ai/queue")
    public ResponseEntity<ApiResponse<AiQueueSummaryDto>> aiQueueSummary(
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok(aiQueueService.getSummary(organizationId)));
    }

    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER','ORG_ADMIN')")
    @PostMapping("/ai/queue")
    public ResponseEntity<ApiResponse<AiJobQueueItem>> enqueueAiJob(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        if (orgId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "organizationId is required");
        }
        var user = tenantAccess.getUser(auth.getName());
        tenantAccess.requireMember(user, orgId);
        String idemKey = body.get("idempotencyKey") != null
                ? String.valueOf(body.get("idempotencyKey"))
                : "ai-" + UUID.randomUUID();
        AiJobQueueItem item = aiQueueService.enqueue(
                orgId,
                user.getId(),
                user.getEmail(),
                String.valueOf(body.getOrDefault("taskType", "GENERAL_TASK")),
                String.valueOf(body.getOrDefault("templateKey", "MATCH_EXPLAIN")),
                String.valueOf(body.getOrDefault("priority", "NORMAL")),
                idemKey,
                (String) body.get("regionCode"),
                String.valueOf(body.getOrDefault("inputPayload", "")),
                (String) body.get("fallbackOutput")
        );
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.ok("AI job queued", item));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/ai/queue/process")
    public ResponseEntity<ApiResponse<List<AiJobQueueItem>>> processAiQueue(
            @RequestParam(defaultValue = "5") int maxItems) {
        return ResponseEntity.ok(ApiResponse.ok("Processed AI queue batch", aiQueueService.processNextBatch(maxItems)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/ai/queue/{jobId}/requeue")
    public ResponseEntity<ApiResponse<AiJobQueueItem>> requeueAiJob(@PathVariable Long jobId) {
        return ResponseEntity.ok(ApiResponse.ok("Job requeued", aiQueueService.requeueDeadLetter(jobId)));
    }

    // 9. Interview Infrastructure
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/interviews/infrastructure")
    public ResponseEntity<ApiResponse<InterviewInfraDto>> interviewInfrastructure() {
        return ResponseEntity.ok(ApiResponse.ok(new InterviewInfraDto(
                regionService.getLocalRegionCode(),
                liveKitTokenService.getLivekitUrl(),
                wsHandler.getActiveConnectionCount(),
                wsHandler.getActiveRoomCount(),
                wsHandler.getTotalReconnects(),
                regionService.listRegions(),
                Instant.now()
        )));
    }

    // 10. Storage Monitoring & Signed URLs
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/storage/summary")
    public ResponseEntity<ApiResponse<StorageSummaryDto>> storageSummary() {
        return ResponseEntity.ok(ApiResponse.ok(storageService.getStorageSummary()));
    }

    @PreAuthorize("isAuthenticated()")
    @PostMapping("/storage/signed-url")
    public ResponseEntity<ApiResponse<SignedUrlDto>> createSignedUrl(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        if (orgId != null) {
            tenantAccess.requireMember(tenantAccess.getUser(auth.getName()), orgId);
        }
        String key = String.valueOf(body.getOrDefault("objectKey", ""));
        int ttl = body.get("ttlSeconds") instanceof Number n ? n.intValue() : 300;
        return ResponseEntity.ok(ApiResponse.ok(storageService.issueSignedUrl(key, orgId, ttl)));
    }

    // 11. Load Test Reports
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/performance-tests")
    public ResponseEntity<ApiResponse<List<PerformanceTestRun>>> listPerformanceTests() {
        return ResponseEntity.ok(ApiResponse.ok(observabilityService.listPerformanceTestRuns()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/performance-tests")
    public ResponseEntity<ApiResponse<PerformanceTestRun>> recordPerformanceTest(
            Authentication auth,
            @RequestBody PerformanceTestRun run) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Performance test run recorded", observabilityService.recordPerformanceTestRun(run, auth.getName())));
    }

    // 12. Disaster Recovery Status, Backups & Drills
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/disaster-recovery/status")
    public ResponseEntity<ApiResponse<DrStatusDto>> drStatus() {
        return ResponseEntity.ok(ApiResponse.ok(drService.getStatus()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/disaster-recovery/backups")
    public ResponseEntity<ApiResponse<BackupMetadata>> recordBackup(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Backup metadata recorded",
                drService.recordBackup(
                        (String) body.get("regionCode"),
                        (String) body.get("backupType"),
                        String.valueOf(body.getOrDefault("storageLocation", "local-unverified")),
                        body.get("sizeBytes") instanceof Number n ? n.longValue() : 0L,
                        (String) body.get("sha256Checksum"),
                        !Boolean.FALSE.equals(body.get("encrypted")),
                        Boolean.TRUE.equals(body.get("offsiteReplicated")),
                        body.get("retentionDays") instanceof Number n ? n.intValue() : 30,
                        auth.getName()
                )));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/disaster-recovery/drills")
    public ResponseEntity<ApiResponse<DisasterRecoveryRun>> recordDrDrill(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("DR drill recorded",
                drService.recordDrill(
                        (String) body.get("drillType"),
                        (String) body.get("regionCode"),
                        body.get("backupId") instanceof Number n ? n.longValue() : null,
                        body.get("rpoTargetSeconds") instanceof Number n ? n.intValue() : 300,
                        body.get("rtoTargetSeconds") instanceof Number n ? n.intValue() : 1800,
                        body.get("rpoAchievedSeconds") instanceof Number n ? n.intValue() : null,
                        body.get("rtoAchievedSeconds") instanceof Number n ? n.intValue() : null,
                        (String) body.get("status"),
                        (String) body.get("targetEnvironment"),
                        (String) body.get("notes"),
                        auth.getName()
                )));
    }

    // 13. SLO & Error Budgets
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/slos")
    public ResponseEntity<ApiResponse<List<SloStatusDto>>> sloDashboard() {
        return ResponseEntity.ok(ApiResponse.ok(observabilityService.evaluateSlos()));
    }

    // 14. Tenant Policies, Feature Flags & Resource Usage
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER','ORG_ADMIN')")
    @GetMapping("/tenants/{organizationId}/region-policy")
    public ResponseEntity<ApiResponse<TenantRegionPolicyDto>> getTenantPolicy(
            Authentication auth,
            @PathVariable Long organizationId) {
        var user = tenantAccess.getUser(auth.getName());
        if (!tenantAccess.isPlatformAdmin(user)) {
            tenantAccess.requireMember(user, organizationId);
        }
        return ResponseEntity.ok(ApiResponse.ok(regionService.getOrCreateTenantPolicy(organizationId)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/tenants/{organizationId}/region-policy")
    public ResponseEntity<ApiResponse<TenantRegionPolicyDto>> updateTenantPolicy(
            @PathVariable Long organizationId,
            @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(ApiResponse.ok("Tenant region policy updated", regionService.updateTenantPolicy(
                organizationId,
                String.valueOf(body.getOrDefault("primaryRegion", "us-east-1")),
                String.valueOf(body.getOrDefault("dataResidencyRegion", "us-east-1")),
                String.valueOf(body.getOrDefault("allowedRegions", "us-east-1")),
                Boolean.TRUE.equals(body.get("allowCrossRegionAi")),
                Boolean.TRUE.equals(body.get("allowCrossRegionMedia")),
                String.valueOf(body.getOrDefault("isolationStrategy", "SHARED_DB")),
                body.get("maxRequestsPerMinute") instanceof Number n ? n.intValue() : 600,
                body.get("maxConcurrentInterviews") instanceof Number n ? n.intValue() : 25,
                body.get("maxAiTokensPerDay") instanceof Number n ? n.longValue() : 250_000L,
                body.get("maxStorageMb") instanceof Number n ? n.intValue() : 10_240
        )));
    }

    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER','ORG_ADMIN')")
    @GetMapping("/tenants/{organizationId}/feature-flags")
    public ResponseEntity<ApiResponse<List<EffectiveFeatureFlagDto>>> getTenantFeatureFlags(
            Authentication auth,
            @PathVariable Long organizationId) {
        var user = tenantAccess.getUser(auth.getName());
        if (!tenantAccess.isPlatformAdmin(user)) {
            tenantAccess.requireMember(user, organizationId);
        }
        return ResponseEntity.ok(ApiResponse.ok(regionService.getEffectiveTenantFlags(organizationId)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/tenants/{organizationId}/feature-flags/{flagKey}")
    public ResponseEntity<ApiResponse<TenantFeatureFlag>> setTenantFeatureFlag(
            Authentication auth,
            @PathVariable Long organizationId,
            @PathVariable String flagKey,
            @RequestBody Map<String, Object> body) {
        boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
        String configJson = body.get("configJson") != null ? String.valueOf(body.get("configJson")) : null;
        return ResponseEntity.ok(ApiResponse.ok("Tenant feature flag updated",
                regionService.setTenantFeatureFlag(organizationId, flagKey, enabled, configJson, auth.getName())));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/tenants/resource-usage")
    public ResponseEntity<ApiResponse<List<TenantResourceUsage>>> tenantResourceUsage(
            @RequestParam(required = false) Long organizationId) {
        List<TenantResourceUsage> data = organizationId != null
                ? tenantUsageRepo.findByOrganizationIdOrderByRecordedAtDesc(organizationId)
                : tenantUsageRepo.findTop100ByOrderByRecordedAtDesc();
        return ResponseEntity.ok(ApiResponse.ok(data));
    }

    // 15. Localization & Timezone Conversion
    @GetMapping("/localization/messages")
    public ResponseEntity<ApiResponse<Map<String, Object>>> localizedMessages(
            @RequestParam(defaultValue = "en-US") String locale,
            @RequestParam(defaultValue = "UI") String channel) {
        return ResponseEntity.ok(ApiResponse.ok(Map.of(
                "locale", localizationService.validateLocale(locale),
                "supportedLocales", LocalizationService.SUPPORTED_LOCALES,
                "messages", localizationService.getMessages(locale, channel)
        )));
    }

    @GetMapping("/localization/format-time")
    public ResponseEntity<ApiResponse<LocalizedTimestampDto>> formatTime(
            @RequestParam(required = false) String utcIso,
            @RequestParam(defaultValue = "UTC") String timezone,
            @RequestParam(defaultValue = "en-US") String locale) {
        Instant instant;
        try {
            instant = (utcIso != null && !utcIso.isBlank()) ? Instant.parse(utcIso) : Instant.now();
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid UTC ISO-8601 timestamp: " + utcIso);
        }
        return ResponseEntity.ok(ApiResponse.ok(localizationService.formatTimestamp(instant, timezone, locale)));
    }

    @GetMapping("/localization/format-currency")
    public ResponseEntity<ApiResponse<LocalizedCurrencyDto>> formatCurrency(
            @RequestParam long amountCents,
            @RequestParam(defaultValue = "USD") String currency,
            @RequestParam(defaultValue = "en-US") String locale) {
        return ResponseEntity.ok(ApiResponse.ok(localizationService.formatCurrency(amountCents, currency, locale)));
    }
}
