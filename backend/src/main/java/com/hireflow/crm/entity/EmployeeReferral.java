package com.hireflow.crm.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "employee_referrals")
public class EmployeeReferral extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "referrer_user_id")
    private Long referrerUserId;

    @Column(name = "referrer_email", nullable = false, length = 255)
    private String referrerEmail;

    @Column(name = "candidate_profile_id")
    private Long candidateProfileId;

    @Column(name = "candidate_name", nullable = false, length = 200)
    private String candidateName;

    @Column(name = "candidate_email", nullable = false, length = 255)
    private String candidateEmail;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "assigned_recruiter_email", length = 255)
    private String assignedRecruiterEmail;

    @Column(name = "referral_status", nullable = false, length = 40)
    private String referralStatus = "SUBMITTED";

    @Column(name = "referrer_comments", columnDefinition = "TEXT")
    private String referrerComments;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public Long getReferrerUserId() { return referrerUserId; }
    public void setReferrerUserId(Long referrerUserId) { this.referrerUserId = referrerUserId; }
    public String getReferrerEmail() { return referrerEmail; }
    public void setReferrerEmail(String referrerEmail) { this.referrerEmail = referrerEmail; }
    public Long getCandidateProfileId() { return candidateProfileId; }
    public void setCandidateProfileId(Long candidateProfileId) { this.candidateProfileId = candidateProfileId; }
    public String getCandidateName() { return candidateName; }
    public void setCandidateName(String candidateName) { this.candidateName = candidateName; }
    public String getCandidateEmail() { return candidateEmail; }
    public void setCandidateEmail(String candidateEmail) { this.candidateEmail = candidateEmail; }
    public Long getJobId() { return jobId; }
    public void setJobId(Long jobId) { this.jobId = jobId; }
    public String getAssignedRecruiterEmail() { return assignedRecruiterEmail; }
    public void setAssignedRecruiterEmail(String assignedRecruiterEmail) { this.assignedRecruiterEmail = assignedRecruiterEmail; }
    public String getReferralStatus() { return referralStatus; }
    public void setReferralStatus(String referralStatus) { this.referralStatus = referralStatus; }
    public String getReferrerComments() { return referrerComments; }
    public void setReferrerComments(String referrerComments) { this.referrerComments = referrerComments; }
}
