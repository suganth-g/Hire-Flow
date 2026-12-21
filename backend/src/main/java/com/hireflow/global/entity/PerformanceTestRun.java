package com.hireflow.global.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "performance_test_runs")
public class PerformanceTestRun extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "test_name", nullable = false, length = 150)
    private String testName;

    @Column(name = "profile_name", nullable = false, length = 60)
    private String profileName;

    @Column(name = "tool_name", nullable = false, length = 40)
    private String toolName = "K6";

    @Column(name = "target_environment", nullable = false, length = 40)
    private String targetEnvironment = "staging";

    @Column(name = "virtual_users", nullable = false)
    private int virtualUsers = 0;

    @Column(name = "total_requests", nullable = false)
    private long totalRequests = 0L;

    @Column(name = "avg_latency_ms", nullable = false)
    private double avgLatencyMs = 0.0;

    @Column(name = "p95_latency_ms", nullable = false)
    private double p95LatencyMs = 0.0;

    @Column(name = "p99_latency_ms", nullable = false)
    private double p99LatencyMs = 0.0;

    @Column(name = "error_rate_percent", nullable = false)
    private double errorRatePercent = 0.0;

    @Column(name = "throughput_rps", nullable = false)
    private double throughputRps = 0.0;

    @Column(name = "cpu_utilization_percent")
    private Double cpuUtilizationPercent;

    @Column(name = "memory_utilization_percent")
    private Double memoryUtilizationPercent;

    @Column(nullable = false, length = 30)
    private String status = "NOT_RUN";

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "executed_by", nullable = false, length = 255)
    private String executedBy;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTestName() { return testName; }
    public void setTestName(String testName) { this.testName = testName; }
    public String getProfileName() { return profileName; }
    public void setProfileName(String profileName) { this.profileName = profileName; }
    public String getToolName() { return toolName; }
    public void setToolName(String toolName) { this.toolName = toolName; }
    public String getTargetEnvironment() { return targetEnvironment; }
    public void setTargetEnvironment(String targetEnvironment) { this.targetEnvironment = targetEnvironment; }
    public int getVirtualUsers() { return virtualUsers; }
    public void setVirtualUsers(int virtualUsers) { this.virtualUsers = virtualUsers; }
    public long getTotalRequests() { return totalRequests; }
    public void setTotalRequests(long totalRequests) { this.totalRequests = totalRequests; }
    public double getAvgLatencyMs() { return avgLatencyMs; }
    public void setAvgLatencyMs(double avgLatencyMs) { this.avgLatencyMs = avgLatencyMs; }
    public double getP95LatencyMs() { return p95LatencyMs; }
    public void setP95LatencyMs(double p95LatencyMs) { this.p95LatencyMs = p95LatencyMs; }
    public double getP99LatencyMs() { return p99LatencyMs; }
    public void setP99LatencyMs(double p99LatencyMs) { this.p99LatencyMs = p99LatencyMs; }
    public double getErrorRatePercent() { return errorRatePercent; }
    public void setErrorRatePercent(double errorRatePercent) { this.errorRatePercent = errorRatePercent; }
    public double getThroughputRps() { return throughputRps; }
    public void setThroughputRps(double throughputRps) { this.throughputRps = throughputRps; }
    public Double getCpuUtilizationPercent() { return cpuUtilizationPercent; }
    public void setCpuUtilizationPercent(Double cpuUtilizationPercent) { this.cpuUtilizationPercent = cpuUtilizationPercent; }
    public Double getMemoryUtilizationPercent() { return memoryUtilizationPercent; }
    public void setMemoryUtilizationPercent(Double memoryUtilizationPercent) { this.memoryUtilizationPercent = memoryUtilizationPercent; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getExecutedBy() { return executedBy; }
    public void setExecutedBy(String executedBy) { this.executedBy = executedBy; }
    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
}
