package com.hireflow.workflow.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "approval_workflows")
public class ApprovalWorkflow extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "approval_type", nullable = false, length = 60)
    private String approvalType;

    @Column(name = "approval_mode", nullable = false, length = 30)
    private String approvalMode = "SEQUENTIAL";

    @Column(name = "levels_json", nullable = false, columnDefinition = "TEXT")
    private String levelsJson;

    @Column(name = "sla_hours", nullable = false)
    private int slaHours = 48;

    @Column(name = "allow_delegation", nullable = false)
    private boolean allowDelegation = true;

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
    public String getApprovalType() { return approvalType; }
    public void setApprovalType(String approvalType) { this.approvalType = approvalType; }
    public String getApprovalMode() { return approvalMode; }
    public void setApprovalMode(String approvalMode) { this.approvalMode = approvalMode; }
    public String getLevelsJson() { return levelsJson; }
    public void setLevelsJson(String levelsJson) { this.levelsJson = levelsJson; }
    public int getSlaHours() { return slaHours; }
    public void setSlaHours(int slaHours) { this.slaHours = slaHours; }
    public boolean isAllowDelegation() { return allowDelegation; }
    public void setAllowDelegation(boolean allowDelegation) { this.allowDelegation = allowDelegation; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getCreatedByEmail() { return createdByEmail; }
    public void setCreatedByEmail(String createdByEmail) { this.createdByEmail = createdByEmail; }
}
