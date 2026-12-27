package com.hireflow.workflow.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "escalation_histories")
public class EscalationHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "policy_id")
    private Long policyId;

    @Column(name = "execution_id")
    private Long executionId;

    @Column(name = "target_type", nullable = false, length = 60)
    private String targetType;

    @Column(name = "target_id", nullable = false, length = 100)
    private String targetId;

    @Column(name = "target_label", nullable = false, length = 255)
    private String targetLabel;

    @Column(name = "due_at")
    private Instant dueAt;

    @Column(name = "overdue_minutes", nullable = false)
    private long overdueMinutes = 0;

    @Column(name = "escalated_to_email", nullable = false, length = 255)
    private String escalatedToEmail;

    @Column(name = "action_taken", nullable = false, length = 255)
    private String actionTaken;

    @Column(nullable = false, length = 30)
    private String status = "NOTIFIED";

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public Long getPolicyId() { return policyId; }
    public void setPolicyId(Long policyId) { this.policyId = policyId; }
    public Long getExecutionId() { return executionId; }
    public void setExecutionId(Long executionId) { this.executionId = executionId; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public String getTargetId() { return targetId; }
    public void setTargetId(String targetId) { this.targetId = targetId; }
    public String getTargetLabel() { return targetLabel; }
    public void setTargetLabel(String targetLabel) { this.targetLabel = targetLabel; }
    public Instant getDueAt() { return dueAt; }
    public void setDueAt(Instant dueAt) { this.dueAt = dueAt; }
    public long getOverdueMinutes() { return overdueMinutes; }
    public void setOverdueMinutes(long overdueMinutes) { this.overdueMinutes = overdueMinutes; }
    public String getEscalatedToEmail() { return escalatedToEmail; }
    public void setEscalatedToEmail(String escalatedToEmail) { this.escalatedToEmail = escalatedToEmail; }
    public String getActionTaken() { return actionTaken; }
    public void setActionTaken(String actionTaken) { this.actionTaken = actionTaken; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
