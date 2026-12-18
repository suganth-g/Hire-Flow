package com.hireflow.ai.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "interview_ai_analyses")
public class InterviewAiAnalysis extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "interview_id", nullable = false)
    private Long interviewId;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "summary_text", nullable = false, columnDefinition = "TEXT")
    private String summaryText;

    @Column(name = "concept_coverage", columnDefinition = "TEXT")
    private String conceptCoverage;

    @Column(name = "evidence_citations", columnDefinition = "TEXT")
    private String evidenceCitations;

    @Column(name = "competency_feedback", columnDefinition = "TEXT")
    private String competencyFeedback;

    @Column(name = "missing_details", columnDefinition = "TEXT")
    private String missingDetails;

    @Column(name = "followup_questions", columnDefinition = "TEXT")
    private String followupQuestions;

    @Column(name = "confidence_level", nullable = false, length = 30)
    private String confidenceLevel = "MEDIUM";

    @Column(name = "limitations_note", nullable = false, columnDefinition = "TEXT")
    private String limitationsNote;

    @Column(name = "human_review_status", nullable = false, length = 40)
    private String humanReviewStatus = "PENDING_HUMAN_REVIEW";

    @Column(name = "reviewed_by_email")
    private String reviewedByEmail;

    @Column(name = "edited_notes", columnDefinition = "TEXT")
    private String editedNotes;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getInterviewId() { return interviewId; }
    public void setInterviewId(Long interviewId) { this.interviewId = interviewId; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public String getSummaryText() { return summaryText; }
    public void setSummaryText(String summaryText) { this.summaryText = summaryText; }
    public String getConceptCoverage() { return conceptCoverage; }
    public void setConceptCoverage(String conceptCoverage) { this.conceptCoverage = conceptCoverage; }
    public String getEvidenceCitations() { return evidenceCitations; }
    public void setEvidenceCitations(String evidenceCitations) { this.evidenceCitations = evidenceCitations; }
    public String getCompetencyFeedback() { return competencyFeedback; }
    public void setCompetencyFeedback(String competencyFeedback) { this.competencyFeedback = competencyFeedback; }
    public String getMissingDetails() { return missingDetails; }
    public void setMissingDetails(String missingDetails) { this.missingDetails = missingDetails; }
    public String getFollowupQuestions() { return followupQuestions; }
    public void setFollowupQuestions(String followupQuestions) { this.followupQuestions = followupQuestions; }
    public String getConfidenceLevel() { return confidenceLevel; }
    public void setConfidenceLevel(String confidenceLevel) { this.confidenceLevel = confidenceLevel; }
    public String getLimitationsNote() { return limitationsNote; }
    public void setLimitationsNote(String limitationsNote) { this.limitationsNote = limitationsNote; }
    public String getHumanReviewStatus() { return humanReviewStatus; }
    public void setHumanReviewStatus(String humanReviewStatus) { this.humanReviewStatus = humanReviewStatus; }
    public String getReviewedByEmail() { return reviewedByEmail; }
    public void setReviewedByEmail(String reviewedByEmail) { this.reviewedByEmail = reviewedByEmail; }
    public String getEditedNotes() { return editedNotes; }
    public void setEditedNotes(String editedNotes) { this.editedNotes = editedNotes; }
}
