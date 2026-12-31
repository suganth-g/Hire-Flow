package com.hireflow.crm.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "candidate_crm_profiles")
public class CandidateCrmProfile extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "full_name", nullable = false, length = 200)
    private String fullName;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(name = "normalized_email", nullable = false, length = 255)
    private String normalizedEmail;

    @Column(length = 80)
    private String phone;

    @Column(name = "normalized_phone", length = 40)
    private String normalizedPhone;

    @Column(length = 150)
    private String location;

    @Column(length = 255)
    private String headline;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Column(name = "resume_url", length = 500)
    private String resumeUrl;

    @Column(name = "portfolio_url", length = 500)
    private String portfolioUrl;

    @Column(name = "linkedin_url", length = 500)
    private String linkedinUrl;

    @Column(name = "github_url", length = 500)
    private String githubUrl;

    @Column(name = "current_company", length = 200)
    private String currentCompany;

    @Column(name = "current_title", length = 150)
    private String currentTitle;

    @Column(columnDefinition = "TEXT")
    private String skills;

    @Column(name = "work_experience", columnDefinition = "TEXT")
    private String workExperience;

    @Column(columnDefinition = "TEXT")
    private String education;

    @Column(name = "experience_years", nullable = false)
    private int experienceYears = 0;

    @Column(name = "availability_status", nullable = false, length = 40)
    private String availabilityStatus = "UNSPECIFIED";

    @Column(name = "interest_level", nullable = false, length = 40)
    private String interestLevel = "WARM";

    @Column(name = "primary_source", nullable = false, length = 60)
    private String primarySource = "DIRECT_APPLICATION";

    @Column(name = "assigned_recruiter_email", length = 255)
    private String assignedRecruiterEmail;

    @Column(name = "engagement_status", nullable = false, length = 40)
    private String engagementStatus = "NEW";

    @Column(name = "engagement_score", nullable = false)
    private int engagementScore = 0;

    @Column(name = "engagement_summary", length = 500)
    private String engagementSummary;

    @Column(name = "profile_visibility", nullable = false, length = 30)
    private String profileVisibility = "ORG_RESTRICTED";

    @Column(name = "last_engaged_at")
    private Instant lastEngagedAt;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @Column(name = "created_by_email", nullable = false, length = 255)
    private String createdByEmail;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getNormalizedEmail() { return normalizedEmail; }
    public void setNormalizedEmail(String normalizedEmail) { this.normalizedEmail = normalizedEmail; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getNormalizedPhone() { return normalizedPhone; }
    public void setNormalizedPhone(String normalizedPhone) { this.normalizedPhone = normalizedPhone; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getHeadline() { return headline; }
    public void setHeadline(String headline) { this.headline = headline; }
    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
    public String getResumeUrl() { return resumeUrl; }
    public void setResumeUrl(String resumeUrl) { this.resumeUrl = resumeUrl; }
    public String getPortfolioUrl() { return portfolioUrl; }
    public void setPortfolioUrl(String portfolioUrl) { this.portfolioUrl = portfolioUrl; }
    public String getLinkedinUrl() { return linkedinUrl; }
    public void setLinkedinUrl(String linkedinUrl) { this.linkedinUrl = linkedinUrl; }
    public String getGithubUrl() { return githubUrl; }
    public void setGithubUrl(String githubUrl) { this.githubUrl = githubUrl; }
    public String getCurrentCompany() { return currentCompany; }
    public void setCurrentCompany(String currentCompany) { this.currentCompany = currentCompany; }
    public String getCurrentTitle() { return currentTitle; }
    public void setCurrentTitle(String currentTitle) { this.currentTitle = currentTitle; }
    public String getSkills() { return skills; }
    public void setSkills(String skills) { this.skills = skills; }
    public String getWorkExperience() { return workExperience; }
    public void setWorkExperience(String workExperience) { this.workExperience = workExperience; }
    public String getEducation() { return education; }
    public void setEducation(String education) { this.education = education; }
    public int getExperienceYears() { return experienceYears; }
    public void setExperienceYears(int experienceYears) { this.experienceYears = experienceYears; }
    public String getAvailabilityStatus() { return availabilityStatus; }
    public void setAvailabilityStatus(String availabilityStatus) { this.availabilityStatus = availabilityStatus; }
    public String getInterestLevel() { return interestLevel; }
    public void setInterestLevel(String interestLevel) { this.interestLevel = interestLevel; }
    public String getPrimarySource() { return primarySource; }
    public void setPrimarySource(String primarySource) { this.primarySource = primarySource; }
    public String getAssignedRecruiterEmail() { return assignedRecruiterEmail; }
    public void setAssignedRecruiterEmail(String assignedRecruiterEmail) { this.assignedRecruiterEmail = assignedRecruiterEmail; }
    public String getEngagementStatus() { return engagementStatus; }
    public void setEngagementStatus(String engagementStatus) { this.engagementStatus = engagementStatus; }
    public int getEngagementScore() { return engagementScore; }
    public void setEngagementScore(int engagementScore) { this.engagementScore = engagementScore; }
    public String getEngagementSummary() { return engagementSummary; }
    public void setEngagementSummary(String engagementSummary) { this.engagementSummary = engagementSummary; }
    public String getProfileVisibility() { return profileVisibility; }
    public void setProfileVisibility(String profileVisibility) { this.profileVisibility = profileVisibility; }
    public Instant getLastEngagedAt() { return lastEngagedAt; }
    public void setLastEngagedAt(Instant lastEngagedAt) { this.lastEngagedAt = lastEngagedAt; }
    public Instant getArchivedAt() { return archivedAt; }
    public void setArchivedAt(Instant archivedAt) { this.archivedAt = archivedAt; }
    public String getCreatedByEmail() { return createdByEmail; }
    public void setCreatedByEmail(String createdByEmail) { this.createdByEmail = createdByEmail; }
}
