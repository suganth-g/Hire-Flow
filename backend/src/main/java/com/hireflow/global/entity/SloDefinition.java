package com.hireflow.global.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "slo_definitions")
public class SloDefinition extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "slo_key", nullable = false, unique = true, length = 80)
    private String sloKey;

    @Column(name = "service_name", nullable = false, length = 80)
    private String serviceName;

    @Column(name = "indicator_type", nullable = false, length = 40)
    private String indicatorType;

    @Column(nullable = false, length = 300)
    private String description;

    @Column(name = "target_percentage", nullable = false)
    private double targetPercentage;

    @Column(name = "latency_threshold_ms")
    private Long latencyThresholdMs;

    @Column(name = "window_days", nullable = false)
    private int windowDays = 30;

    @Column(nullable = false)
    private boolean enabled = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getSloKey() { return sloKey; }
    public void setSloKey(String sloKey) { this.sloKey = sloKey; }
    public String getServiceName() { return serviceName; }
    public void setServiceName(String serviceName) { this.serviceName = serviceName; }
    public String getIndicatorType() { return indicatorType; }
    public void setIndicatorType(String indicatorType) { this.indicatorType = indicatorType; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public double getTargetPercentage() { return targetPercentage; }
    public void setTargetPercentage(double targetPercentage) { this.targetPercentage = targetPercentage; }
    public Long getLatencyThresholdMs() { return latencyThresholdMs; }
    public void setLatencyThresholdMs(Long latencyThresholdMs) { this.latencyThresholdMs = latencyThresholdMs; }
    public int getWindowDays() { return windowDays; }
    public void setWindowDays(int windowDays) { this.windowDays = windowDays; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
