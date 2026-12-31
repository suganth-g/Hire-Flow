package com.hireflow.crm.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "recruitment_campaigns")
public class RecruitmentCampaign extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "campaign_type", nullable = false, length = 60)
    private String campaignType = "GENERAL_TALENT";

    @Column(columnDefinition = "TEXT")
    private String objective;

    @Column(nullable = false, length = 30)
    private String status = "DRAFT";

    @Column(name = "target_pool_ids", length = 255)
    private String targetPoolIds;

    @Column(name = "associated_job_ids", length = 255)
    private String associatedJobIds;

    @Column(name = "assigned_recruiter_emails", length = 500)
    private String assignedRecruiterEmails;

    @Column(name = "starts_at")
    private Instant startsAt;

    @Column(name = "ends_at")
    private Instant endsAt;

    @Column(name = "applications_generated", nullable = false)
    private int applicationsGenerated = 0;

    @Column(name = "interview_conversions", nullable = false)
    private int interviewConversions = 0;

    @Column(name = "created_by_email", nullable = false, length = 255)
    private String createdByEmail;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCampaignType() { return campaignType; }
    public void setCampaignType(String campaignType) { this.campaignType = campaignType; }
    public String getObjective() { return objective; }
    public void setObjective(String objective) { this.objective = objective; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getTargetPoolIds() { return targetPoolIds; }
    public void setTargetPoolIds(String targetPoolIds) { this.targetPoolIds = targetPoolIds; }
    public String getAssociatedJobIds() { return associatedJobIds; }
    public void setAssociatedJobIds(String associatedJobIds) { this.associatedJobIds = associatedJobIds; }
    public String getAssignedRecruiterEmails() { return assignedRecruiterEmails; }
    public void setAssignedRecruiterEmails(String assignedRecruiterEmails) { this.assignedRecruiterEmails = assignedRecruiterEmails; }
    public Instant getStartsAt() { return startsAt; }
    public void setStartsAt(Instant startsAt) { this.startsAt = startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public void setEndsAt(Instant endsAt) { this.endsAt = endsAt; }
    public int getApplicationsGenerated() { return applicationsGenerated; }
    public void setApplicationsGenerated(int applicationsGenerated) { this.applicationsGenerated = applicationsGenerated; }
    public int getInterviewConversions() { return interviewConversions; }
    public void setInterviewConversions(int interviewConversions) { this.interviewConversions = interviewConversions; }
    public String getCreatedByEmail() { return createdByEmail; }
    public void setCreatedByEmail(String createdByEmail) { this.createdByEmail = createdByEmail; }
}
