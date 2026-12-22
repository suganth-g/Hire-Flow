package com.hireflow.ai.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "interview_ai_preparations")
public class InterviewAiPreparation extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "interview_id", nullable = false)
    private Long interviewId;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "job_role", nullable = false, length = 150)
    private String jobRole;

    @Column(nullable = false, length = 30)
    private String difficulty = "MEDIUM";

    @Column(name = "suggested_questions_json", nullable = false, columnDefinition = "TEXT")
    private String suggestedQuestionsJson;

    @Column(name = "custom_questions_json", columnDefinition = "TEXT")
    private String customQuestionsJson;

    @Column(name = "interviewer_notes", columnDefinition = "TEXT")
    private String interviewerNotes;

    @Column(name = "prep_summary", columnDefinition = "TEXT")
    private String prepSummary;

    @Column(name = "created_by_email", nullable = false)
    private String createdByEmail;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getInterviewId() {
        return interviewId;
    }

    public void setInterviewId(Long interviewId) {
        this.interviewId = interviewId;
    }

    public Long getOrganizationId() {
        return organizationId;
    }

    public void setOrganizationId(Long organizationId) {
        this.organizationId = organizationId;
    }

    public String getJobRole() {
        return jobRole;
    }

    public void setJobRole(String jobRole) {
        this.jobRole = jobRole;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(String difficulty) {
        this.difficulty = difficulty;
    }

    public String getSuggestedQuestionsJson() {
        return suggestedQuestionsJson;
    }

    public void setSuggestedQuestionsJson(String suggestedQuestionsJson) {
        this.suggestedQuestionsJson = suggestedQuestionsJson;
    }

    public String getCustomQuestionsJson() {
        return customQuestionsJson;
    }

    public void setCustomQuestionsJson(String customQuestionsJson) {
        this.customQuestionsJson = customQuestionsJson;
    }

    public String getInterviewerNotes() {
        return interviewerNotes;
    }

    public void setInterviewerNotes(String interviewerNotes) {
        this.interviewerNotes = interviewerNotes;
    }

    public String getPrepSummary() {
        return prepSummary;
    }

    public void setPrepSummary(String prepSummary) {
        this.prepSummary = prepSummary;
    }

    public String getCreatedByEmail() {
        return createdByEmail;
    }

    public void setCreatedByEmail(String createdByEmail) {
        this.createdByEmail = createdByEmail;
    }
}
