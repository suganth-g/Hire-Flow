package com.hireflow.crm.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "talent_rediscovery_results")
public class TalentRediscoveryResult extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "saved_search_id")
    private Long savedSearchId;

    @Column(name = "candidate_profile_id", nullable = false)
    private Long candidateProfileId;

    @Column(name = "relevance_score", nullable = false)
    private int relevanceScore = 0;

    @Column(name = "matched_skills_json", nullable = false, columnDefinition = "TEXT")
    private String matchedSkillsJson = "[]";

    @Column(name = "missing_skills_json", nullable = false, columnDefinition = "TEXT")
    private String missingSkillsJson = "[]";

    @Column(name = "missing_info_note", length = 500)
    private String missingInfoNote;

    @Column(name = "evidence_explanation", nullable = false, columnDefinition = "TEXT")
    private String evidenceExplanation;

    @Column(name = "overridden_by_email", length = 255)
    private String overriddenByEmail;

    @Column(name = "override_status", nullable = false, length = 40)
    private String overrideStatus = "ACTIVE";

    @Column(name = "override_notes", columnDefinition = "TEXT")
    private String overrideNotes;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public Long getJobId() { return jobId; }
    public void setJobId(Long jobId) { this.jobId = jobId; }
    public Long getSavedSearchId() { return savedSearchId; }
    public void setSavedSearchId(Long savedSearchId) { this.savedSearchId = savedSearchId; }
    public Long getCandidateProfileId() { return candidateProfileId; }
    public void setCandidateProfileId(Long candidateProfileId) { this.candidateProfileId = candidateProfileId; }
    public int getRelevanceScore() { return relevanceScore; }
    public void setRelevanceScore(int relevanceScore) { this.relevanceScore = relevanceScore; }
    public String getMatchedSkillsJson() { return matchedSkillsJson; }
    public void setMatchedSkillsJson(String matchedSkillsJson) { this.matchedSkillsJson = matchedSkillsJson; }
    public String getMissingSkillsJson() { return missingSkillsJson; }
    public void setMissingSkillsJson(String missingSkillsJson) { this.missingSkillsJson = missingSkillsJson; }
    public String getMissingInfoNote() { return missingInfoNote; }
    public void setMissingInfoNote(String missingInfoNote) { this.missingInfoNote = missingInfoNote; }
    public String getEvidenceExplanation() { return evidenceExplanation; }
    public void setEvidenceExplanation(String evidenceExplanation) { this.evidenceExplanation = evidenceExplanation; }
    public String getOverriddenByEmail() { return overriddenByEmail; }
    public void setOverriddenByEmail(String overriddenByEmail) { this.overriddenByEmail = overriddenByEmail; }
    public String getOverrideStatus() { return overrideStatus; }
    public void setOverrideStatus(String overrideStatus) { this.overrideStatus = overrideStatus; }
    public String getOverrideNotes() { return overrideNotes; }
    public void setOverrideNotes(String overrideNotes) { this.overrideNotes = overrideNotes; }
}
