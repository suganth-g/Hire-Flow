package com.hireflow.privacy.entity;

import com.hireflow.auth.entity.User;
import com.hireflow.common.entity.BaseEntity;
import com.hireflow.enterprise.entity.Organization;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "data_deletion_requests")
public class DataDeletionRequest extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id")
    private Organization organization;

    @Column(nullable = false, length = 40)
    private String status = "PENDING_CONFIRMATION";

    @Column(name = "confirmation_phrase", length = 100)
    private String confirmationPhrase;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(name = "legal_retention_note", columnDefinition = "TEXT")
    private String legalRetentionNote;

    @Column(name = "approved_by_email")
    private String approvedByEmail;

    @Column(name = "executed_at")
    private Instant executedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public Organization getOrganization() { return organization; }
    public void setOrganization(Organization organization) { this.organization = organization; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getConfirmationPhrase() { return confirmationPhrase; }
    public void setConfirmationPhrase(String confirmationPhrase) { this.confirmationPhrase = confirmationPhrase; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getLegalRetentionNote() { return legalRetentionNote; }
    public void setLegalRetentionNote(String legalRetentionNote) { this.legalRetentionNote = legalRetentionNote; }
    public String getApprovedByEmail() { return approvedByEmail; }
    public void setApprovedByEmail(String approvedByEmail) { this.approvedByEmail = approvedByEmail; }
    public Instant getExecutedAt() { return executedAt; }
    public void setExecutedAt(Instant executedAt) { this.executedAt = executedAt; }
}
