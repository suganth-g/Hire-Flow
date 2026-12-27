package com.hireflow.workflow.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "workflow_rules")
public class WorkflowRule extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "workflow_id")
    private Long workflowId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "rule_category", nullable = false, length = 60)
    private String ruleCategory = "APPLICATION_ROUTING";

    @Column(name = "trigger_event", nullable = false, length = 100)
    private String triggerEvent;

    @Column(name = "condition_field", length = 80)
    private String conditionField;

    @Column(name = "condition_operator", length = 30)
    private String conditionOperator;

    @Column(name = "condition_value", length = 255)
    private String conditionValue;

    @Column(name = "action_type", nullable = false, length = 80)
    private String actionType;

    @Column(name = "action_config_json", nullable = false, columnDefinition = "TEXT")
    private String actionConfigJson = "{}";

    @Column(name = "requires_human_approval", nullable = false)
    private boolean requiresHumanApproval = true;

    @Column(name = "priority_order", nullable = false)
    private int priorityOrder = 1;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "created_by_email", nullable = false, length = 255)
    private String createdByEmail;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public Long getWorkflowId() { return workflowId; }
    public void setWorkflowId(Long workflowId) { this.workflowId = workflowId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getRuleCategory() { return ruleCategory; }
    public void setRuleCategory(String ruleCategory) { this.ruleCategory = ruleCategory; }
    public String getTriggerEvent() { return triggerEvent; }
    public void setTriggerEvent(String triggerEvent) { this.triggerEvent = triggerEvent; }
    public String getConditionField() { return conditionField; }
    public void setConditionField(String conditionField) { this.conditionField = conditionField; }
    public String getConditionOperator() { return conditionOperator; }
    public void setConditionOperator(String conditionOperator) { this.conditionOperator = conditionOperator; }
    public String getConditionValue() { return conditionValue; }
    public void setConditionValue(String conditionValue) { this.conditionValue = conditionValue; }
    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }
    public String getActionConfigJson() { return actionConfigJson; }
    public void setActionConfigJson(String actionConfigJson) { this.actionConfigJson = actionConfigJson; }
    public boolean isRequiresHumanApproval() { return requiresHumanApproval; }
    public void setRequiresHumanApproval(boolean requiresHumanApproval) { this.requiresHumanApproval = requiresHumanApproval; }
    public int getPriorityOrder() { return priorityOrder; }
    public void setPriorityOrder(int priorityOrder) { this.priorityOrder = priorityOrder; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getCreatedByEmail() { return createdByEmail; }
    public void setCreatedByEmail(String createdByEmail) { this.createdByEmail = createdByEmail; }
}
