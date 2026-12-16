package com.hireflow.privacy.entity;

import com.hireflow.enterprise.entity.Organization;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "organization_retention_settings")
public class OrganizationRetentionSetting {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false, unique = true)
    private Organization organization;

    @Column(name = "candidate_retention_days", nullable = false)
    private int candidateRetentionDays = 365;

    @Column(name = "recording_retention_days", nullable = false)
    private int recordingRetentionDays = 90;

    @Column(name = "audit_log_retention_days", nullable = false)
    private int auditLogRetentionDays = 2555;

    @Column(name = "legal_hold_enabled", nullable = false)
    private boolean legalHoldEnabled = false;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Organization getOrganization() { return organization; }
    public void setOrganization(Organization organization) { this.organization = organization; }
    public int getCandidateRetentionDays() { return candidateRetentionDays; }
    public void setCandidateRetentionDays(int candidateRetentionDays) { this.candidateRetentionDays = candidateRetentionDays; }
    public int getRecordingRetentionDays() { return recordingRetentionDays; }
    public void setRecordingRetentionDays(int recordingRetentionDays) { this.recordingRetentionDays = recordingRetentionDays; }
    public int getAuditLogRetentionDays() { return auditLogRetentionDays; }
    public void setAuditLogRetentionDays(int auditLogRetentionDays) { this.auditLogRetentionDays = auditLogRetentionDays; }
    public boolean isLegalHoldEnabled() { return legalHoldEnabled; }
    public void setLegalHoldEnabled(boolean legalHoldEnabled) { this.legalHoldEnabled = legalHoldEnabled; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
