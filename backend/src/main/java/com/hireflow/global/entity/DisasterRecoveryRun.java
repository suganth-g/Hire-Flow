package com.hireflow.global.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "disaster_recovery_runs")
public class DisasterRecoveryRun extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_key", nullable = false, unique = true, length = 120)
    private String runKey;

    @Column(name = "drill_type", nullable = false, length = 40)
    private String drillType;

    @Column(name = "region_code", nullable = false, length = 40)
    private String regionCode = "us-east-1";

    @Column(name = "backup_id")
    private Long backupId;

    @Column(name = "rpo_target_seconds", nullable = false)
    private int rpoTargetSeconds = 300;

    @Column(name = "rto_target_seconds", nullable = false)
    private int rtoTargetSeconds = 1800;

    @Column(name = "rpo_achieved_seconds")
    private Integer rpoAchievedSeconds;

    @Column(name = "rto_achieved_seconds")
    private Integer rtoAchievedSeconds;

    @Column(nullable = false, length = 30)
    private String status = "PLANNED";

    @Column(nullable = false)
    private boolean verified = false;

    @Column(name = "target_environment", nullable = false, length = 60)
    private String targetEnvironment = "isolated-drill";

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
    public String getRunKey() { return runKey; }
    public void setRunKey(String runKey) { this.runKey = runKey; }
    public String getDrillType() { return drillType; }
    public void setDrillType(String drillType) { this.drillType = drillType; }
    public String getRegionCode() { return regionCode; }
    public void setRegionCode(String regionCode) { this.regionCode = regionCode; }
    public Long getBackupId() { return backupId; }
    public void setBackupId(Long backupId) { this.backupId = backupId; }
    public int getRpoTargetSeconds() { return rpoTargetSeconds; }
    public void setRpoTargetSeconds(int rpoTargetSeconds) { this.rpoTargetSeconds = rpoTargetSeconds; }
    public int getRtoTargetSeconds() { return rtoTargetSeconds; }
    public void setRtoTargetSeconds(int rtoTargetSeconds) { this.rtoTargetSeconds = rtoTargetSeconds; }
    public Integer getRpoAchievedSeconds() { return rpoAchievedSeconds; }
    public void setRpoAchievedSeconds(Integer rpoAchievedSeconds) { this.rpoAchievedSeconds = rpoAchievedSeconds; }
    public Integer getRtoAchievedSeconds() { return rtoAchievedSeconds; }
    public void setRtoAchievedSeconds(Integer rtoAchievedSeconds) { this.rtoAchievedSeconds = rtoAchievedSeconds; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }
    public String getTargetEnvironment() { return targetEnvironment; }
    public void setTargetEnvironment(String targetEnvironment) { this.targetEnvironment = targetEnvironment; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getExecutedBy() { return executedBy; }
    public void setExecutedBy(String executedBy) { this.executedBy = executedBy; }
    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
}
