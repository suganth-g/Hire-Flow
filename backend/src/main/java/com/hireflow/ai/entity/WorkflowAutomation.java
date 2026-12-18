package com.hireflow.ai.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "workflow_automations")
public class WorkflowAutomation extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(nullable = false)
    private String name;

    @Column(name = "trigger_event", nullable = false, length = 100)
    private String triggerEvent;

    @Column(name = "action_type", nullable = false, length = 100)
    private String actionType;

    @Column(name = "action_config", columnDefinition = "TEXT")
    private String actionConfig;

    @Column(nullable = false)
    private int version = 1;

    @Column(name = "require_human_approval", nullable = false)
    private boolean requireHumanApproval = false;

    @Column(nullable = false)
    private boolean enabled = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getTriggerEvent() { return triggerEvent; }
    public void setTriggerEvent(String triggerEvent) { this.triggerEvent = triggerEvent; }
    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }
    public String getActionConfig() { return actionConfig; }
    public void setActionConfig(String actionConfig) { this.actionConfig = actionConfig; }
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
    public boolean isRequireHumanApproval() { return requireHumanApproval; }
    public void setRequireHumanApproval(boolean requireHumanApproval) { this.requireHumanApproval = requireHumanApproval; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
