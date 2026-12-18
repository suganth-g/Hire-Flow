package com.hireflow.ai.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "candidate_job_matches")
public class CandidateJobMatch extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "candidate_user_id")
    private Long candidateUserId;

    @Column(name = "parse_job_id")
    private Long parseJobId;

    @Column(name = "candidate_label", nullable = false, length = 200)
    private String candidateLabel;

    @Column(name = "match_score", nullable = false)
    private int matchScore = 0;

    @Column(name = "skills_overlap", columnDefinition = "TEXT")
    private String skillsOverlap;

    @Column(name = "skills_gap", columnDefinition = "TEXT")
    private String skillsGap;

    @Column(name = "missing_information", columnDefinition = "TEXT")
    private String missingInformation;

    @Column(name = "relevant_experience_summary", columnDefinition = "TEXT")
    private String relevantExperienceSummary;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "mandatory_met", nullable = false)
    private boolean mandatoryMet = true;

    @Column(name = "human_review_status", nullable = false, length = 40)
    private String humanReviewStatus = "PENDING_REVIEW";

    @Column(name = "reviewed_by_email")
    private String reviewedByEmail;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public Long getJobId() { return jobId; }
    public void setJobId(Long jobId) { this.jobId = jobId; }
    public Long getCandidateUserId() { return candidateUserId; }
    public void setCandidateUserId(Long candidateUserId) { this.candidateUserId = candidateUserId; }
    public Long getParseJobId() { return parseJobId; }
    public void setParseJobId(Long parseJobId) { this.parseJobId = parseJobId; }
    public String getCandidateLabel() { return candidateLabel; }
    public void setCandidateLabel(String candidateLabel) { this.candidateLabel = candidateLabel; }
    public int getMatchScore() { return matchScore; }
    public void setMatchScore(int matchScore) { this.matchScore = matchScore; }
    public String getSkillsOverlap() { return skillsOverlap; }
    public void setSkillsOverlap(String skillsOverlap) { this.skillsOverlap = skillsOverlap; }
    public String getSkillsGap() { return skillsGap; }
    public void setSkillsGap(String skillsGap) { this.skillsGap = skillsGap; }
    public String getMissingInformation() { return missingInformation; }
    public void setMissingInformation(String missingInformation) { this.missingInformation = missingInformation; }
    public String getRelevantExperienceSummary() { return relevantExperienceSummary; }
    public void setRelevantExperienceSummary(String relevantExperienceSummary) { this.relevantExperienceSummary = relevantExperienceSummary; }
    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
    public boolean isMandatoryMet() { return mandatoryMet; }
    public void setMandatoryMet(boolean mandatoryMet) { this.mandatoryMet = mandatoryMet; }
    public String getHumanReviewStatus() { return humanReviewStatus; }
    public void setHumanReviewStatus(String humanReviewStatus) { this.humanReviewStatus = humanReviewStatus; }
    public String getReviewedByEmail() { return reviewedByEmail; }
    public void setReviewedByEmail(String reviewedByEmail) { this.reviewedByEmail = reviewedByEmail; }
    public Instant getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
}
