package com.hireflow.workflow.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "interview_assessment_assignments")
public class InterviewAssessmentAssignment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "execution_id")
    private Long executionId;

    @Column(name = "application_id")
    private Long applicationId;

    @Column(name = "assignment_type", nullable = false, length = 30)
    private String assignmentType;

    @Column(name = "interview_id")
    private Long interviewId;

    @Column(name = "assessment_id")
    private Long assessmentId;

    @Column(name = "candidate_email", nullable = false, length = 255)
    private String candidateEmail;

    @Column(name = "panel_emails", length = 500)
    private String panelEmails;

    @Column(name = "evaluator_email", length = 255)
    private String evaluatorEmail;

    @Column(nullable = false, length = 40)
    private String status = "ASSIGNED";

    @Column(name = "due_at")
    private Instant dueAt;

    @Column(name = "feedback_submitted", nullable = false)
    private boolean feedbackSubmitted = false;

    @Column(nullable = false)
    private boolean escalated = false;

    @Column(columnDefinition = "TEXT")
    private String notes;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public Long getExecutionId() { return executionId; }
    public void setExecutionId(Long executionId) { this.executionId = executionId; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public String getAssignmentType() { return assignmentType; }
    public void setAssignmentType(String assignmentType) { this.assignmentType = assignmentType; }
    public Long getInterviewId() { return interviewId; }
    public void setInterviewId(Long interviewId) { this.interviewId = interviewId; }
    public Long getAssessmentId() { return assessmentId; }
    public void setAssessmentId(Long assessmentId) { this.assessmentId = assessmentId; }
    public String getCandidateEmail() { return candidateEmail; }
    public void setCandidateEmail(String candidateEmail) { this.candidateEmail = candidateEmail; }
    public String getPanelEmails() { return panelEmails; }
    public void setPanelEmails(String panelEmails) { this.panelEmails = panelEmails; }
    public String getEvaluatorEmail() { return evaluatorEmail; }
    public void setEvaluatorEmail(String evaluatorEmail) { this.evaluatorEmail = evaluatorEmail; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getDueAt() { return dueAt; }
    public void setDueAt(Instant dueAt) { this.dueAt = dueAt; }
    public boolean isFeedbackSubmitted() { return feedbackSubmitted; }
    public void setFeedbackSubmitted(boolean feedbackSubmitted) { this.feedbackSubmitted = feedbackSubmitted; }
    public boolean isEscalated() { return escalated; }
    public void setEscalated(boolean escalated) { this.escalated = escalated; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
