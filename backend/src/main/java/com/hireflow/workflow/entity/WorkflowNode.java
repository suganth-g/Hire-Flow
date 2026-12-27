package com.hireflow.workflow.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "workflow_nodes")
public class WorkflowNode extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workflow_version_id", nullable = false)
    private Long workflowVersionId;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "node_key", nullable = false, length = 80)
    private String nodeKey;

    @Column(name = "node_type", nullable = false, length = 60)
    private String nodeType;

    @Column(nullable = false, length = 150)
    private String label;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "stage_order", nullable = false)
    private int stageOrder = 0;

    @Column(name = "position_x", nullable = false)
    private int positionX = 100;

    @Column(name = "position_y", nullable = false)
    private int positionY = 100;

    @Column(name = "allowed_roles", nullable = false, length = 255)
    private String allowedRoles = "ORG_ADMIN,RECRUITER,HIRING_MANAGER";

    @Column(name = "entry_conditions_json", nullable = false, columnDefinition = "TEXT")
    private String entryConditionsJson = "[]";

    @Column(name = "exit_conditions_json", nullable = false, columnDefinition = "TEXT")
    private String exitConditionsJson = "[]";

    @Column(name = "action_config_json", nullable = false, columnDefinition = "TEXT")
    private String actionConfigJson = "{}";

    @Column(name = "sla_hours", nullable = false)
    private int slaHours = 48;

    @Column(name = "timeout_hours", nullable = false)
    private int timeoutHours = 72;

    @Column(name = "max_retries", nullable = false)
    private int maxRetries = 2;

    @Column(name = "requires_human_decision", nullable = false)
    private boolean requiresHumanDecision = false;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getWorkflowVersionId() { return workflowVersionId; }
    public void setWorkflowVersionId(Long workflowVersionId) { this.workflowVersionId = workflowVersionId; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public String getNodeKey() { return nodeKey; }
    public void setNodeKey(String nodeKey) { this.nodeKey = nodeKey; }
    public String getNodeType() { return nodeType; }
    public void setNodeType(String nodeType) { this.nodeType = nodeType; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public int getStageOrder() { return stageOrder; }
    public void setStageOrder(int stageOrder) { this.stageOrder = stageOrder; }
    public int getPositionX() { return positionX; }
    public void setPositionX(int positionX) { this.positionX = positionX; }
    public int getPositionY() { return positionY; }
    public void setPositionY(int positionY) { this.positionY = positionY; }
    public String getAllowedRoles() { return allowedRoles; }
    public void setAllowedRoles(String allowedRoles) { this.allowedRoles = allowedRoles; }
    public String getEntryConditionsJson() { return entryConditionsJson; }
    public void setEntryConditionsJson(String entryConditionsJson) { this.entryConditionsJson = entryConditionsJson; }
    public String getExitConditionsJson() { return exitConditionsJson; }
    public void setExitConditionsJson(String exitConditionsJson) { this.exitConditionsJson = exitConditionsJson; }
    public String getActionConfigJson() { return actionConfigJson; }
    public void setActionConfigJson(String actionConfigJson) { this.actionConfigJson = actionConfigJson; }
    public int getSlaHours() { return slaHours; }
    public void setSlaHours(int slaHours) { this.slaHours = slaHours; }
    public int getTimeoutHours() { return timeoutHours; }
    public void setTimeoutHours(int timeoutHours) { this.timeoutHours = timeoutHours; }
    public int getMaxRetries() { return maxRetries; }
    public void setMaxRetries(int maxRetries) { this.maxRetries = maxRetries; }
    public boolean isRequiresHumanDecision() { return requiresHumanDecision; }
    public void setRequiresHumanDecision(boolean requiresHumanDecision) { this.requiresHumanDecision = requiresHumanDecision; }
}
