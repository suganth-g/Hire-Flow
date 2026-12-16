package com.hireflow.platform.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "service_health_records")
public class ServiceHealthRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "service_name", nullable = false, length = 80)
    private String serviceName;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(name = "latency_ms", nullable = false)
    private long latencyMs = 0;

    @Column(length = 500)
    private String details;

    @Column(name = "checked_at", nullable = false)
    private Instant checkedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getServiceName() { return serviceName; }
    public void setServiceName(String serviceName) { this.serviceName = serviceName; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public long getLatencyMs() { return latencyMs; }
    public void setLatencyMs(long latencyMs) { this.latencyMs = latencyMs; }
    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
    public Instant getCheckedAt() { return checkedAt; }
    public void setCheckedAt(Instant checkedAt) { this.checkedAt = checkedAt; }
}
