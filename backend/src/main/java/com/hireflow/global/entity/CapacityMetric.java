package com.hireflow.global.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "capacity_metrics")
public class CapacityMetric {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "region_code", nullable = false, length = 40)
    private String regionCode = "us-east-1";

    @Column(name = "instance_id", nullable = false, length = 120)
    private String instanceId;

    @Column(name = "total_requests", nullable = false)
    private long totalRequests = 0L;

    @Column(name = "error_rate_percent", nullable = false)
    private double errorRatePercent = 0.0;

    @Column(name = "avg_latency_ms", nullable = false)
    private double avgLatencyMs = 0.0;

    @Column(name = "p95_latency_ms", nullable = false)
    private long p95LatencyMs = 0L;

    @Column(name = "p99_latency_ms", nullable = false)
    private long p99LatencyMs = 0L;

    @Column(name = "jvm_used_mb", nullable = false)
    private long jvmUsedMb = 0L;

    @Column(name = "jvm_max_mb", nullable = false)
    private long jvmMaxMb = 0L;

    @Column(name = "db_active_connections", nullable = false)
    private int dbActiveConnections = 0;

    @Column(name = "db_idle_connections", nullable = false)
    private int dbIdleConnections = 0;

    @Column(name = "active_ws_connections", nullable = false)
    private int activeWsConnections = 0;

    @Column(name = "ai_queue_depth", nullable = false)
    private int aiQueueDepth = 0;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRegionCode() { return regionCode; }
    public void setRegionCode(String regionCode) { this.regionCode = regionCode; }
    public String getInstanceId() { return instanceId; }
    public void setInstanceId(String instanceId) { this.instanceId = instanceId; }
    public long getTotalRequests() { return totalRequests; }
    public void setTotalRequests(long totalRequests) { this.totalRequests = totalRequests; }
    public double getErrorRatePercent() { return errorRatePercent; }
    public void setErrorRatePercent(double errorRatePercent) { this.errorRatePercent = errorRatePercent; }
    public double getAvgLatencyMs() { return avgLatencyMs; }
    public void setAvgLatencyMs(double avgLatencyMs) { this.avgLatencyMs = avgLatencyMs; }
    public long getP95LatencyMs() { return p95LatencyMs; }
    public void setP95LatencyMs(long p95LatencyMs) { this.p95LatencyMs = p95LatencyMs; }
    public long getP99LatencyMs() { return p99LatencyMs; }
    public void setP99LatencyMs(long p99LatencyMs) { this.p99LatencyMs = p99LatencyMs; }
    public long getJvmUsedMb() { return jvmUsedMb; }
    public void setJvmUsedMb(long jvmUsedMb) { this.jvmUsedMb = jvmUsedMb; }
    public long getJvmMaxMb() { return jvmMaxMb; }
    public void setJvmMaxMb(long jvmMaxMb) { this.jvmMaxMb = jvmMaxMb; }
    public int getDbActiveConnections() { return dbActiveConnections; }
    public void setDbActiveConnections(int dbActiveConnections) { this.dbActiveConnections = dbActiveConnections; }
    public int getDbIdleConnections() { return dbIdleConnections; }
    public void setDbIdleConnections(int dbIdleConnections) { this.dbIdleConnections = dbIdleConnections; }
    public int getActiveWsConnections() { return activeWsConnections; }
    public void setActiveWsConnections(int activeWsConnections) { this.activeWsConnections = activeWsConnections; }
    public int getAiQueueDepth() { return aiQueueDepth; }
    public void setAiQueueDepth(int aiQueueDepth) { this.aiQueueDepth = aiQueueDepth; }
    public Instant getRecordedAt() { return recordedAt; }
    public void setRecordedAt(Instant recordedAt) { this.recordedAt = recordedAt; }
}
