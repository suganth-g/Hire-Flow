package com.hireflow.global.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "tenant_resource_usage")
public class TenantResourceUsage {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "metric_window", nullable = false, length = 20)
    private String metricWindow;

    @Column(name = "api_requests", nullable = false)
    private long apiRequests = 0L;

    @Column(name = "rate_limited_requests", nullable = false)
    private long rateLimitedRequests = 0L;

    @Column(name = "db_rows_estimated", nullable = false)
    private long dbRowsEstimated = 0L;

    @Column(name = "storage_bytes_used", nullable = false)
    private long storageBytesUsed = 0L;

    @Column(name = "ai_tokens_used", nullable = false)
    private long aiTokensUsed = 0L;

    @Column(name = "active_interviews", nullable = false)
    private int activeInterviews = 0;

    @Column(name = "coding_submissions", nullable = false)
    private int codingSubmissions = 0;

    @Column(name = "cache_hits", nullable = false)
    private long cacheHits = 0L;

    @Column(name = "cache_misses", nullable = false)
    private long cacheMisses = 0L;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public String getMetricWindow() { return metricWindow; }
    public void setMetricWindow(String metricWindow) { this.metricWindow = metricWindow; }
    public long getApiRequests() { return apiRequests; }
    public void setApiRequests(long apiRequests) { this.apiRequests = apiRequests; }
    public long getRateLimitedRequests() { return rateLimitedRequests; }
    public void setRateLimitedRequests(long rateLimitedRequests) { this.rateLimitedRequests = rateLimitedRequests; }
    public long getDbRowsEstimated() { return dbRowsEstimated; }
    public void setDbRowsEstimated(long dbRowsEstimated) { this.dbRowsEstimated = dbRowsEstimated; }
    public long getStorageBytesUsed() { return storageBytesUsed; }
    public void setStorageBytesUsed(long storageBytesUsed) { this.storageBytesUsed = storageBytesUsed; }
    public long getAiTokensUsed() { return aiTokensUsed; }
    public void setAiTokensUsed(long aiTokensUsed) { this.aiTokensUsed = aiTokensUsed; }
    public int getActiveInterviews() { return activeInterviews; }
    public void setActiveInterviews(int activeInterviews) { this.activeInterviews = activeInterviews; }
    public int getCodingSubmissions() { return codingSubmissions; }
    public void setCodingSubmissions(int codingSubmissions) { this.codingSubmissions = codingSubmissions; }
    public long getCacheHits() { return cacheHits; }
    public void setCacheHits(long cacheHits) { this.cacheHits = cacheHits; }
    public long getCacheMisses() { return cacheMisses; }
    public void setCacheMisses(long cacheMisses) { this.cacheMisses = cacheMisses; }
    public Instant getRecordedAt() { return recordedAt; }
    public void setRecordedAt(Instant recordedAt) { this.recordedAt = recordedAt; }
}
