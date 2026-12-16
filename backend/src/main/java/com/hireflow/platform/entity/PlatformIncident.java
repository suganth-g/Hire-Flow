package com.hireflow.platform.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "platform_incidents")
public class PlatformIncident extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "incident_key", nullable = false, unique = true, length = 40)
    private String incidentKey;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, length = 30)
    private String severity = "MEDIUM";

    @Column(nullable = false, length = 30)
    private String status = "INVESTIGATING";

    @Column(name = "owner_email", length = 255)
    private String ownerEmail;

    @Column(name = "customer_impact", columnDefinition = "TEXT")
    private String customerImpact;

    @Column(name = "recovery_actions", columnDefinition = "TEXT")
    private String recoveryActions;

    @Column(name = "post_incident_report", columnDefinition = "TEXT")
    private String postIncidentReport;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "created_by", nullable = false, length = 255)
    private String createdBy;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getIncidentKey() { return incidentKey; }
    public void setIncidentKey(String incidentKey) { this.incidentKey = incidentKey; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getOwnerEmail() { return ownerEmail; }
    public void setOwnerEmail(String ownerEmail) { this.ownerEmail = ownerEmail; }
    public String getCustomerImpact() { return customerImpact; }
    public void setCustomerImpact(String customerImpact) { this.customerImpact = customerImpact; }
    public String getRecoveryActions() { return recoveryActions; }
    public void setRecoveryActions(String recoveryActions) { this.recoveryActions = recoveryActions; }
    public String getPostIncidentReport() { return postIncidentReport; }
    public void setPostIncidentReport(String postIncidentReport) { this.postIncidentReport = postIncidentReport; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
}
