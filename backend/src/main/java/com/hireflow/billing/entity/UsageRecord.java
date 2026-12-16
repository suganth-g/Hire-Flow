package com.hireflow.billing.entity;

import com.hireflow.enterprise.entity.Organization;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
        name = "usage_records",
        uniqueConstraints = @UniqueConstraint(columnNames = {"organization_id", "period_month"})
)
public class UsageRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Column(name = "period_month", nullable = false, length = 10)
    private String periodMonth;

    @Column(name = "active_jobs", nullable = false)
    private int activeJobs = 0;

    @Column(name = "recruiter_seats", nullable = false)
    private int recruiterSeats = 0;

    @Column(name = "candidate_records", nullable = false)
    private int candidateRecords = 0;

    @Column(name = "monthly_interviews", nullable = false)
    private int monthlyInterviews = 0;

    @Column(name = "coding_assessments", nullable = false)
    private int codingAssessments = 0;

    @Column(name = "ai_calls", nullable = false)
    private int aiCalls = 0;

    @Column(name = "storage_mb", nullable = false)
    private int storageMb = 0;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Organization getOrganization() { return organization; }
    public void setOrganization(Organization organization) { this.organization = organization; }
    public String getPeriodMonth() { return periodMonth; }
    public void setPeriodMonth(String periodMonth) { this.periodMonth = periodMonth; }
    public int getActiveJobs() { return activeJobs; }
    public void setActiveJobs(int activeJobs) { this.activeJobs = activeJobs; }
    public int getRecruiterSeats() { return recruiterSeats; }
    public void setRecruiterSeats(int recruiterSeats) { this.recruiterSeats = recruiterSeats; }
    public int getCandidateRecords() { return candidateRecords; }
    public void setCandidateRecords(int candidateRecords) { this.candidateRecords = candidateRecords; }
    public int getMonthlyInterviews() { return monthlyInterviews; }
    public void setMonthlyInterviews(int monthlyInterviews) { this.monthlyInterviews = monthlyInterviews; }
    public int getCodingAssessments() { return codingAssessments; }
    public void setCodingAssessments(int codingAssessments) { this.codingAssessments = codingAssessments; }
    public int getAiCalls() { return aiCalls; }
    public void setAiCalls(int aiCalls) { this.aiCalls = aiCalls; }
    public int getStorageMb() { return storageMb; }
    public void setStorageMb(int storageMb) { this.storageMb = storageMb; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
