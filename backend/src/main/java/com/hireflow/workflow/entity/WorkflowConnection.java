package com.hireflow.workflow.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "workflow_connections")
public class WorkflowConnection extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workflow_version_id", nullable = false)
    private Long workflowVersionId;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "source_node_key", nullable = false, length = 80)
    private String sourceNodeKey;

    @Column(name = "target_node_key", nullable = false, length = 80)
    private String targetNodeKey;

    @Column(name = "condition_label", length = 120)
    private String conditionLabel;

    @Column(name = "condition_rule_json", columnDefinition = "TEXT")
    private String conditionRuleJson;

    @Column(name = "priority_order", nullable = false)
    private int priorityOrder = 0;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getWorkflowVersionId() { return workflowVersionId; }
    public void setWorkflowVersionId(Long workflowVersionId) { this.workflowVersionId = workflowVersionId; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public String getSourceNodeKey() { return sourceNodeKey; }
    public void setSourceNodeKey(String sourceNodeKey) { this.sourceNodeKey = sourceNodeKey; }
    public String getTargetNodeKey() { return targetNodeKey; }
    public void setTargetNodeKey(String targetNodeKey) { this.targetNodeKey = targetNodeKey; }
    public String getConditionLabel() { return conditionLabel; }
    public void setConditionLabel(String conditionLabel) { this.conditionLabel = conditionLabel; }
    public String getConditionRuleJson() { return conditionRuleJson; }
    public void setConditionRuleJson(String conditionRuleJson) { this.conditionRuleJson = conditionRuleJson; }
    public int getPriorityOrder() { return priorityOrder; }
    public void setPriorityOrder(int priorityOrder) { this.priorityOrder = priorityOrder; }
}
