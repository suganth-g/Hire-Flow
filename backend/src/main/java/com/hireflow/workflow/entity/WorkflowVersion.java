package com.hireflow.workflow.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "workflow_versions")
public class WorkflowVersion extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workflow_id", nullable = false)
    private Long workflowId;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "version_number", nullable = false)
    private int versionNumber = 1;

    @Column(nullable = false, length = 30)
    private String status = "DRAFT";

    @Column(name = "change_notes", length = 500)
    private String changeNotes;

    @Column(name = "definition_checksum", length = 64)
    private String definitionChecksum;

    @Column(name = "is_valid", nullable = false)
    private boolean valid = false;

    @Column(name = "validation_summary", columnDefinition = "TEXT")
    private String validationSummary;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "published_by_email", length = 255)
    private String publishedByEmail;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getWorkflowId() { return workflowId; }
    public void setWorkflowId(Long workflowId) { this.workflowId = workflowId; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public int getVersionNumber() { return versionNumber; }
    public void setVersionNumber(int versionNumber) { this.versionNumber = versionNumber; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getChangeNotes() { return changeNotes; }
    public void setChangeNotes(String changeNotes) { this.changeNotes = changeNotes; }
    public String getDefinitionChecksum() { return definitionChecksum; }
    public void setDefinitionChecksum(String definitionChecksum) { this.definitionChecksum = definitionChecksum; }
    public boolean isValid() { return valid; }
    public void setValid(boolean valid) { this.valid = valid; }
    public String getValidationSummary() { return validationSummary; }
    public void setValidationSummary(String validationSummary) { this.validationSummary = validationSummary; }
    public Instant getPublishedAt() { return publishedAt; }
    public void setPublishedAt(Instant publishedAt) { this.publishedAt = publishedAt; }
    public String getPublishedByEmail() { return publishedByEmail; }
    public void setPublishedByEmail(String publishedByEmail) { this.publishedByEmail = publishedByEmail; }
}
