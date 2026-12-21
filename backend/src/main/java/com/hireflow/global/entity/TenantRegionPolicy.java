package com.hireflow.global.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "tenant_region_policies")
public class TenantRegionPolicy extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false, unique = true)
    private Long organizationId;

    @Column(name = "primary_region", nullable = false, length = 40)
    private String primaryRegion = "us-east-1";

    @Column(name = "data_residency_region", nullable = false, length = 40)
    private String dataResidencyRegion = "us-east-1";

    @Column(name = "allowed_regions", nullable = false, length = 255)
    private String allowedRegions = "us-east-1";

    @Column(name = "allow_cross_region_ai", nullable = false)
    private boolean allowCrossRegionAi = false;

    @Column(name = "allow_cross_region_media", nullable = false)
    private boolean allowCrossRegionMedia = false;

    @Column(name = "isolation_strategy", nullable = false, length = 30)
    private String isolationStrategy = "SHARED_DB";

    @Column(name = "routing_key", length = 100)
    private String routingKey;

    @Column(name = "max_requests_per_minute", nullable = false)
    private int maxRequestsPerMinute = 600;

    @Column(name = "max_concurrent_interviews", nullable = false)
    private int maxConcurrentInterviews = 25;

    @Column(name = "max_ai_tokens_per_day", nullable = false)
    private long maxAiTokensPerDay = 250_000L;

    @Column(name = "max_storage_mb", nullable = false)
    private int maxStorageMb = 10_240;

    @Column(name = "encryption_key_alias", length = 120)
    private String encryptionKeyAlias;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public String getPrimaryRegion() { return primaryRegion; }
    public void setPrimaryRegion(String primaryRegion) { this.primaryRegion = primaryRegion; }
    public String getDataResidencyRegion() { return dataResidencyRegion; }
    public void setDataResidencyRegion(String dataResidencyRegion) { this.dataResidencyRegion = dataResidencyRegion; }
    public String getAllowedRegions() { return allowedRegions; }
    public void setAllowedRegions(String allowedRegions) { this.allowedRegions = allowedRegions; }
    public boolean isAllowCrossRegionAi() { return allowCrossRegionAi; }
    public void setAllowCrossRegionAi(boolean allowCrossRegionAi) { this.allowCrossRegionAi = allowCrossRegionAi; }
    public boolean isAllowCrossRegionMedia() { return allowCrossRegionMedia; }
    public void setAllowCrossRegionMedia(boolean allowCrossRegionMedia) { this.allowCrossRegionMedia = allowCrossRegionMedia; }
    public String getIsolationStrategy() { return isolationStrategy; }
    public void setIsolationStrategy(String isolationStrategy) { this.isolationStrategy = isolationStrategy; }
    public String getRoutingKey() { return routingKey; }
    public void setRoutingKey(String routingKey) { this.routingKey = routingKey; }
    public int getMaxRequestsPerMinute() { return maxRequestsPerMinute; }
    public void setMaxRequestsPerMinute(int maxRequestsPerMinute) { this.maxRequestsPerMinute = maxRequestsPerMinute; }
    public int getMaxConcurrentInterviews() { return maxConcurrentInterviews; }
    public void setMaxConcurrentInterviews(int maxConcurrentInterviews) { this.maxConcurrentInterviews = maxConcurrentInterviews; }
    public long getMaxAiTokensPerDay() { return maxAiTokensPerDay; }
    public void setMaxAiTokensPerDay(long maxAiTokensPerDay) { this.maxAiTokensPerDay = maxAiTokensPerDay; }
    public int getMaxStorageMb() { return maxStorageMb; }
    public void setMaxStorageMb(int maxStorageMb) { this.maxStorageMb = maxStorageMb; }
    public String getEncryptionKeyAlias() { return encryptionKeyAlias; }
    public void setEncryptionKeyAlias(String encryptionKeyAlias) { this.encryptionKeyAlias = encryptionKeyAlias; }
}
