package com.hireflow.workflow.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "escalation_policies")
public class EscalationPolicy extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "target_type", nullable = false, length = 60)
    private String targetType;

    @Column(name = "sla_hours", nullable = false)
    private int slaHours = 48;

    @Column(name = "reminder_interval_hours", nullable = false)
    private int reminderIntervalHours = 12;

    @Column(name = "escalate_to_role", nullable = false, length = 50)
    private String escalateToRole = "ORG_ADMIN";

    @Column(name = "escalate_to_email", length = 255)
    private String escalateToEmail;

    @Column(name = "notify_channels", nullable = false, length = 100)
    private String notifyChannels = "IN_APP";

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "created_by_email", nullable = false, length = 255)
    private String createdByEmail;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public int getSlaHours() { return slaHours; }
    public void setSlaHours(int slaHours) { this.slaHours = slaHours; }
    public int getReminderIntervalHours() { return reminderIntervalHours; }
    public void setReminderIntervalHours(int reminderIntervalHours) { this.reminderIntervalHours = reminderIntervalHours; }
    public String getEscalateToRole() { return escalateToRole; }
    public void setEscalateToRole(String escalateToRole) { this.escalateToRole = escalateToRole; }
    public String getEscalateToEmail() { return escalateToEmail; }
    public void setEscalateToEmail(String escalateToEmail) { this.escalateToEmail = escalateToEmail; }
    public String getNotifyChannels() { return notifyChannels; }
    public void setNotifyChannels(String notifyChannels) { this.notifyChannels = notifyChannels; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getCreatedByEmail() { return createdByEmail; }
    public void setCreatedByEmail(String createdByEmail) { this.createdByEmail = createdByEmail; }
}
