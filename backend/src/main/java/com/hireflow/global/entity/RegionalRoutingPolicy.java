package com.hireflow.global.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "regional_routing_policies")
public class RegionalRoutingPolicy extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_key", nullable = false, unique = true, length = 80)
    private String policyKey;

    @Column(nullable = false, length = 40)
    private String strategy = "RESIDENCY_THEN_LATENCY";

    @Column(name = "primary_region", nullable = false, length = 40)
    private String primaryRegion = "us-east-1";

    @Column(name = "fallback_region", nullable = false, length = 40)
    private String fallbackRegion = "us-east-1";

    @Column(name = "allow_cross_region_failover", nullable = false)
    private boolean allowCrossRegionFailover = false;

    @Column(name = "health_check_interval_seconds", nullable = false)
    private int healthCheckIntervalSeconds = 30;

    @Column(name = "max_error_rate_threshold", nullable = false)
    private double maxErrorRateThreshold = 5.0;

    @Column(nullable = false)
    private boolean enabled = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPolicyKey() { return policyKey; }
    public void setPolicyKey(String policyKey) { this.policyKey = policyKey; }
    public String getStrategy() { return strategy; }
    public void setStrategy(String strategy) { this.strategy = strategy; }
    public String getPrimaryRegion() { return primaryRegion; }
    public void setPrimaryRegion(String primaryRegion) { this.primaryRegion = primaryRegion; }
    public String getFallbackRegion() { return fallbackRegion; }
    public void setFallbackRegion(String fallbackRegion) { this.fallbackRegion = fallbackRegion; }
    public boolean isAllowCrossRegionFailover() { return allowCrossRegionFailover; }
    public void setAllowCrossRegionFailover(boolean allowCrossRegionFailover) { this.allowCrossRegionFailover = allowCrossRegionFailover; }
    public int getHealthCheckIntervalSeconds() { return healthCheckIntervalSeconds; }
    public void setHealthCheckIntervalSeconds(int healthCheckIntervalSeconds) { this.healthCheckIntervalSeconds = healthCheckIntervalSeconds; }
    public double getMaxErrorRateThreshold() { return maxErrorRateThreshold; }
    public void setMaxErrorRateThreshold(double maxErrorRateThreshold) { this.maxErrorRateThreshold = maxErrorRateThreshold; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
