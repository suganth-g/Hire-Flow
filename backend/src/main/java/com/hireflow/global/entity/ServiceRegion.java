package com.hireflow.global.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "service_regions")
public class ServiceRegion extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "region_code", nullable = false, unique = true, length = 40)
    private String regionCode;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(name = "cloud_provider", nullable = false, length = 40)
    private String cloudProvider = "PORTABLE_DOCKER";

    @Column(nullable = false, length = 60)
    private String geography;

    @Column(name = "deployment_status", nullable = false, length = 30)
    private String deploymentStatus = "PLANNED";

    @Column(name = "is_primary", nullable = false)
    private boolean primary = false;

    @Column(name = "data_residency_zone", nullable = false, length = 40)
    private String dataResidencyZone;

    @Column(name = "api_endpoint", length = 255)
    private String apiEndpoint;

    @Column(name = "livekit_endpoint", length = 255)
    private String livekitEndpoint;

    @Column(name = "turn_endpoint", length = 255)
    private String turnEndpoint;

    @Column(name = "storage_bucket", length = 150)
    private String storageBucket;

    @Column(name = "redis_endpoint", length = 255)
    private String redisEndpoint;

    @Column(name = "db_replica_endpoint", length = 255)
    private String dbReplicaEndpoint;

    @Column(name = "rpo_target_seconds", nullable = false)
    private int rpoTargetSeconds = 300;

    @Column(name = "rto_target_seconds", nullable = false)
    private int rtoTargetSeconds = 1800;

    @Column(nullable = false)
    private boolean enabled = false;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRegionCode() { return regionCode; }
    public void setRegionCode(String regionCode) { this.regionCode = regionCode; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getCloudProvider() { return cloudProvider; }
    public void setCloudProvider(String cloudProvider) { this.cloudProvider = cloudProvider; }
    public String getGeography() { return geography; }
    public void setGeography(String geography) { this.geography = geography; }
    public String getDeploymentStatus() { return deploymentStatus; }
    public void setDeploymentStatus(String deploymentStatus) { this.deploymentStatus = deploymentStatus; }
    public boolean isPrimary() { return primary; }
    public void setPrimary(boolean primary) { this.primary = primary; }
    public String getDataResidencyZone() { return dataResidencyZone; }
    public void setDataResidencyZone(String dataResidencyZone) { this.dataResidencyZone = dataResidencyZone; }
    public String getApiEndpoint() { return apiEndpoint; }
    public void setApiEndpoint(String apiEndpoint) { this.apiEndpoint = apiEndpoint; }
    public String getLivekitEndpoint() { return livekitEndpoint; }
    public void setLivekitEndpoint(String livekitEndpoint) { this.livekitEndpoint = livekitEndpoint; }
    public String getTurnEndpoint() { return turnEndpoint; }
    public void setTurnEndpoint(String turnEndpoint) { this.turnEndpoint = turnEndpoint; }
    public String getStorageBucket() { return storageBucket; }
    public void setStorageBucket(String storageBucket) { this.storageBucket = storageBucket; }
    public String getRedisEndpoint() { return redisEndpoint; }
    public void setRedisEndpoint(String redisEndpoint) { this.redisEndpoint = redisEndpoint; }
    public String getDbReplicaEndpoint() { return dbReplicaEndpoint; }
    public void setDbReplicaEndpoint(String dbReplicaEndpoint) { this.dbReplicaEndpoint = dbReplicaEndpoint; }
    public int getRpoTargetSeconds() { return rpoTargetSeconds; }
    public void setRpoTargetSeconds(int rpoTargetSeconds) { this.rpoTargetSeconds = rpoTargetSeconds; }
    public int getRtoTargetSeconds() { return rtoTargetSeconds; }
    public void setRtoTargetSeconds(int rtoTargetSeconds) { this.rtoTargetSeconds = rtoTargetSeconds; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
