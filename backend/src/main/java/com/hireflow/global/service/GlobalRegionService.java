package com.hireflow.global.service;

import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.repository.OrganizationRepository;
import com.hireflow.global.entity.*;
import com.hireflow.global.repository.*;
import com.hireflow.platform.service.PlatformMonitoringService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

/**
 * Manages global regions, routing policies, tenant data-residency rules,
 * tenant-level feature flags, and honest regional health tracking.
 */
@Service
public class GlobalRegionService {

    public record RegionDto(
            Long id, String regionCode, String displayName, String cloudProvider, String geography,
            String deploymentStatus, boolean primary, String dataResidencyZone,
            String apiEndpoint, String livekitEndpoint, String turnEndpoint,
            String storageBucket, String redisEndpoint, String dbReplicaEndpoint,
            int rpoTargetSeconds, int rtoTargetSeconds, boolean enabled
    ) {}

    public record TenantRegionPolicyDto(
            Long organizationId, String primaryRegion, String dataResidencyRegion,
            String allowedRegions, boolean allowCrossRegionAi, boolean allowCrossRegionMedia,
            String isolationStrategy, String routingKey, int maxRequestsPerMinute,
            int maxConcurrentInterviews, long maxAiTokensPerDay, int maxStorageMb,
            String encryptionKeyAlias
    ) {}

    public record EffectiveFeatureFlagDto(
            String flagKey, String description, boolean globalDefault,
            boolean tenantOverridden, boolean effectiveEnabled, String configJson
    ) {}

    private final ServiceRegionRepository regionRepo;
    private final RegionalRoutingPolicyRepository routingRepo;
    private final RegionalServiceHealthRepository regionalHealthRepo;
    private final TenantRegionPolicyRepository tenantPolicyRepo;
    private final TenantFeatureFlagRepository tenantFlagRepo;
    private final OrganizationRepository organizationRepo;
    private final PlatformMonitoringService monitoringService;
    private final TenantCacheService cacheService;
    private final JdbcTemplate jdbcTemplate;
    private final String localRegionCode;

    public GlobalRegionService(
            ServiceRegionRepository regionRepo,
            RegionalRoutingPolicyRepository routingRepo,
            RegionalServiceHealthRepository regionalHealthRepo,
            TenantRegionPolicyRepository tenantPolicyRepo,
            TenantFeatureFlagRepository tenantFlagRepo,
            OrganizationRepository organizationRepo,
            PlatformMonitoringService monitoringService,
            TenantCacheService cacheService,
            JdbcTemplate jdbcTemplate,
            @Value("${app.region.code:us-east-1}") String localRegionCode) {
        this.regionRepo = regionRepo;
        this.routingRepo = routingRepo;
        this.regionalHealthRepo = regionalHealthRepo;
        this.tenantPolicyRepo = tenantPolicyRepo;
        this.tenantFlagRepo = tenantFlagRepo;
        this.organizationRepo = organizationRepo;
        this.monitoringService = monitoringService;
        this.cacheService = cacheService;
        this.jdbcTemplate = jdbcTemplate;
        this.localRegionCode = localRegionCode;
    }

    public String getLocalRegionCode() {
        return localRegionCode;
    }

    @Transactional(readOnly = true)
    public List<RegionDto> listRegions() {
        return regionRepo.findAllByOrderByPrimaryDescRegionCodeAsc().stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public RegionDto updateRegionEndpoints(
            String regionCode, String apiEndpoint, String livekitEndpoint, String turnEndpoint,
            String storageBucket, String redisEndpoint, String dbReplicaEndpoint,
            String deploymentStatus, Boolean enabled) {
        ServiceRegion r = regionRepo.findByRegionCode(regionCode)
                .orElseThrow(() -> new ResourceNotFoundException("Region not found: " + regionCode));
        if (apiEndpoint != null) r.setApiEndpoint(apiEndpoint);
        if (livekitEndpoint != null) r.setLivekitEndpoint(livekitEndpoint);
        if (turnEndpoint != null) r.setTurnEndpoint(turnEndpoint);
        if (storageBucket != null) r.setStorageBucket(storageBucket);
        if (redisEndpoint != null) r.setRedisEndpoint(redisEndpoint);
        if (dbReplicaEndpoint != null) r.setDbReplicaEndpoint(dbReplicaEndpoint);
        if (deploymentStatus != null && Set.of("ACTIVE", "PLANNED", "DEGRADED", "MAINTENANCE", "NOT_DEPLOYED").contains(deploymentStatus.toUpperCase(Locale.ROOT))) {
            r.setDeploymentStatus(deploymentStatus.toUpperCase(Locale.ROOT));
        }
        if (enabled != null) r.setEnabled(enabled);
        return toDto(regionRepo.save(r));
    }

    @Transactional(readOnly = true)
    public RegionalRoutingPolicy getRoutingPolicy() {
        return routingRepo.findByPolicyKey("DEFAULT_GLOBAL_ROUTING")
                .orElseGet(() -> {
                    RegionalRoutingPolicy p = new RegionalRoutingPolicy();
                    p.setPolicyKey("DEFAULT_GLOBAL_ROUTING");
                    return p;
                });
    }

    @Transactional
    public RegionalRoutingPolicy updateRoutingPolicy(
            String strategy, String primaryRegion, String fallbackRegion,
            boolean allowCrossRegionFailover, int healthCheckIntervalSeconds, double maxErrorRateThreshold) {
        if (!Set.of("RESIDENCY_THEN_LATENCY", "LATENCY", "FAILOVER_ONLY", "PINNED").contains(strategy.toUpperCase(Locale.ROOT))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported routing strategy: " + strategy);
        }
        RegionalRoutingPolicy p = routingRepo.findByPolicyKey("DEFAULT_GLOBAL_ROUTING")
                .orElseGet(() -> {
                    RegionalRoutingPolicy created = new RegionalRoutingPolicy();
                    created.setPolicyKey("DEFAULT_GLOBAL_ROUTING");
                    return created;
                });
        p.setStrategy(strategy.toUpperCase(Locale.ROOT));
        p.setPrimaryRegion(primaryRegion);
        p.setFallbackRegion(fallbackRegion);
        p.setAllowCrossRegionFailover(allowCrossRegionFailover);
        p.setHealthCheckIntervalSeconds(Math.max(10, healthCheckIntervalSeconds));
        p.setMaxErrorRateThreshold(Math.max(0.1, Math.min(50.0, maxErrorRateThreshold)));
        return routingRepo.save(p);
    }

    @Transactional
    public TenantRegionPolicyDto getOrCreateTenantPolicy(Long organizationId) {
        TenantRegionPolicy policy = tenantPolicyRepo.findByOrganizationId(organizationId)
                .orElseGet(() -> {
                    Organization org = organizationRepo.findById(organizationId)
                            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
                    TenantRegionPolicy created = new TenantRegionPolicy();
                    created.setOrganizationId(org.getId());
                    created.setPrimaryRegion(localRegionCode);
                    created.setDataResidencyRegion(localRegionCode);
                    created.setAllowedRegions(localRegionCode);
                    return tenantPolicyRepo.save(created);
                });
        return toPolicyDto(policy);
    }

    @Transactional
    public TenantRegionPolicyDto updateTenantPolicy(
            Long organizationId, String primaryRegion, String dataResidencyRegion,
            String allowedRegions, boolean allowCrossRegionAi, boolean allowCrossRegionMedia,
            String isolationStrategy, int maxRequestsPerMinute, int maxConcurrentInterviews,
            long maxAiTokensPerDay, int maxStorageMb) {
        if (!Set.of("SHARED_DB", "SCHEMA_PER_TENANT", "DB_PER_TENANT").contains(isolationStrategy.toUpperCase(Locale.ROOT))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid isolation strategy: " + isolationStrategy);
        }
        TenantRegionPolicy p = tenantPolicyRepo.findByOrganizationId(organizationId)
                .orElseGet(() -> {
                    organizationRepo.findById(organizationId)
                            .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
                    TenantRegionPolicy created = new TenantRegionPolicy();
                    created.setOrganizationId(organizationId);
                    return created;
                });
        p.setPrimaryRegion(primaryRegion);
        p.setDataResidencyRegion(dataResidencyRegion);
        p.setAllowedRegions(allowedRegions);
        p.setAllowCrossRegionAi(allowCrossRegionAi);
        p.setAllowCrossRegionMedia(allowCrossRegionMedia);
        p.setIsolationStrategy(isolationStrategy.toUpperCase(Locale.ROOT));
        p.setMaxRequestsPerMinute(Math.max(10, maxRequestsPerMinute));
        p.setMaxConcurrentInterviews(Math.max(1, maxConcurrentInterviews));
        p.setMaxAiTokensPerDay(Math.max(1000L, maxAiTokensPerDay));
        p.setMaxStorageMb(Math.max(64, maxStorageMb));
        p = tenantPolicyRepo.save(p);
        cacheService.evict(organizationId, "region_policy", "current");
        return toPolicyDto(p);
    }

    /**
     * Enforces data-residency boundaries before processing data or routing media/AI across regions.
     */
    @Transactional(readOnly = true)
    public void validateRegionAccess(Long organizationId, String targetRegion, String workloadType) {
        if (organizationId == null || targetRegion == null || targetRegion.isBlank()) {
            return;
        }
        TenantRegionPolicy policy = tenantPolicyRepo.findByOrganizationId(organizationId).orElse(null);
        if (policy == null) {
            return;
        }
        Set<String> allowed = new HashSet<>();
        for (String r : policy.getAllowedRegions().split(",")) {
            if (!r.isBlank()) allowed.add(r.trim().toLowerCase(Locale.ROOT));
        }
        String target = targetRegion.trim().toLowerCase(Locale.ROOT);
        if (allowed.contains(target)) {
            return;
        }
        if ("AI".equalsIgnoreCase(workloadType) && policy.isAllowCrossRegionAi()) {
            return;
        }
        if ("MEDIA".equalsIgnoreCase(workloadType) && policy.isAllowCrossRegionMedia()) {
            return;
        }
        throw new ApiException(HttpStatus.FORBIDDEN,
                "Data residency policy blocks " + workloadType + " processing in region '" + targetRegion
                        + "' for organization #" + organizationId + " (allowed: " + policy.getAllowedRegions() + ")");
    }

    @Transactional(readOnly = true)
    public String resolveInterviewLiveKitUrl(Long organizationId, String requestedRegion, String defaultUrl) {
        String candidateRegion = (requestedRegion != null && !requestedRegion.isBlank()) ? requestedRegion : localRegionCode;
        validateRegionAccess(organizationId, candidateRegion, "MEDIA");
        return regionRepo.findByRegionCode(candidateRegion)
                .filter(ServiceRegion::isEnabled)
                .map(ServiceRegion::getLivekitEndpoint)
                .filter(url -> url != null && !url.isBlank())
                .orElse(defaultUrl);
    }

    @Transactional
    public List<RegionalServiceHealth> probeAndRecordRegionalHealth() {
        var localHealth = monitoringService.checkAllServices(false);
        List<RegionalServiceHealth> saved = new ArrayList<>();
        for (var probe : localHealth.services()) {
            RegionalServiceHealth rec = new RegionalServiceHealth();
            rec.setRegionCode(localRegionCode);
            rec.setServiceName(probe.serviceName());
            rec.setStatus(probe.status());
            rec.setLatencyMs(probe.latencyMs());
            rec.setErrorMessage("UP".equals(probe.status()) || "NOT_CONFIGURED".equals(probe.status()) || "SANDBOX_FALLBACK".equals(probe.status()) ? null : probe.details());
            rec.setCheckedAt(probe.checkedAt());
            saved.add(regionalHealthRepo.save(rec));
        }
        // Honestly report planned remote regions as NOT_DEPLOYED rather than fabricating UP status
        for (ServiceRegion r : regionRepo.findAllByOrderByPrimaryDescRegionCodeAsc()) {
            if (!r.getRegionCode().equalsIgnoreCase(localRegionCode) && !r.isEnabled()) {
                RegionalServiceHealth rec = new RegionalServiceHealth();
                rec.setRegionCode(r.getRegionCode());
                rec.setServiceName("REGION_DEPLOYMENT");
                rec.setStatus("NOT_DEPLOYED");
                rec.setLatencyMs(0L);
                rec.setErrorMessage("Region is marked " + r.getDeploymentStatus() + " (no remote probe target deployed)");
                rec.setCheckedAt(Instant.now());
                saved.add(regionalHealthRepo.save(rec));
            }
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public List<RegionalServiceHealth> listRecentRegionalHealth() {
        return regionalHealthRepo.findTop50ByOrderByCheckedAtDesc();
    }

    @Transactional(readOnly = true)
    public List<EffectiveFeatureFlagDto> getEffectiveTenantFlags(Long organizationId) {
        List<Map<String, Object>> globalFlags = jdbcTemplate.queryForList(
                "SELECT flag_key, description, enabled FROM feature_flags ORDER BY flag_key ASC");
        Map<String, TenantFeatureFlag> overrides = new HashMap<>();
        for (TenantFeatureFlag tf : tenantFlagRepo.findByOrganizationIdOrderByFlagKeyAsc(organizationId)) {
            overrides.put(tf.getFlagKey(), tf);
        }
        List<EffectiveFeatureFlagDto> result = new ArrayList<>();
        for (Map<String, Object> row : globalFlags) {
            String key = String.valueOf(row.get("flag_key"));
            String desc = row.get("description") != null ? String.valueOf(row.get("description")) : "";
            boolean globalEnabled = Boolean.TRUE.equals(row.get("enabled"));
            TenantFeatureFlag override = overrides.get(key);
            result.add(new EffectiveFeatureFlagDto(
                    key, desc, globalEnabled, override != null,
                    override != null ? override.isEnabled() : globalEnabled,
                    override != null ? override.getConfigJson() : null
            ));
        }
        return result;
    }

    @Transactional
    public TenantFeatureFlag setTenantFeatureFlag(
            Long organizationId, String flagKey, boolean enabled, String configJson, String actorEmail) {
        TenantFeatureFlag tf = tenantFlagRepo.findByOrganizationIdAndFlagKey(organizationId, flagKey)
                .orElseGet(() -> {
                    TenantFeatureFlag created = new TenantFeatureFlag();
                    created.setOrganizationId(organizationId);
                    created.setFlagKey(flagKey);
                    return created;
                });
        tf.setEnabled(enabled);
        tf.setConfigJson(configJson);
        tf.setUpdatedByEmail(actorEmail);
        tf = tenantFlagRepo.save(tf);
        cacheService.evict(organizationId, "feature_flags", flagKey);
        return tf;
    }

    private RegionDto toDto(ServiceRegion r) {
        return new RegionDto(
                r.getId(), r.getRegionCode(), r.getDisplayName(), r.getCloudProvider(), r.getGeography(),
                r.getDeploymentStatus(), r.isPrimary(), r.getDataResidencyZone(),
                r.getApiEndpoint(), r.getLivekitEndpoint(), r.getTurnEndpoint(),
                r.getStorageBucket(), r.getRedisEndpoint(), r.getDbReplicaEndpoint(),
                r.getRpoTargetSeconds(), r.getRtoTargetSeconds(), r.isEnabled()
        );
    }

    private TenantRegionPolicyDto toPolicyDto(TenantRegionPolicy p) {
        return new TenantRegionPolicyDto(
                p.getOrganizationId(), p.getPrimaryRegion(), p.getDataResidencyRegion(),
                p.getAllowedRegions(), p.isAllowCrossRegionAi(), p.isAllowCrossRegionMedia(),
                p.getIsolationStrategy(), p.getRoutingKey(), p.getMaxRequestsPerMinute(),
                p.getMaxConcurrentInterviews(), p.getMaxAiTokensPerDay(), p.getMaxStorageMb(),
                p.getEncryptionKeyAlias()
        );
    }
}
