package com.hireflow.billing.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "subscription_plans")
public class SubscriptionPlan extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "monthly_price_cents", nullable = false)
    private int monthlyPriceCents;

    @Column(name = "annual_price_cents", nullable = false)
    private int annualPriceCents;

    @Column(nullable = false, length = 10)
    private String currency = "USD";

    @Column(name = "max_users", nullable = false)
    private int maxUsers;

    @Column(name = "max_jobs", nullable = false)
    private int maxJobs;

    @Column(name = "max_candidates", nullable = false)
    private int maxCandidates;

    @Column(name = "max_interviews_per_month", nullable = false)
    private int maxInterviewsPerMonth;

    @Column(name = "max_assessments", nullable = false)
    private int maxAssessments;

    @Column(name = "max_ai_calls", nullable = false)
    private int maxAiCalls;

    @Column(name = "max_storage_mb", nullable = false)
    private int maxStorageMb;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String features;

    @Column(name = "trial_days", nullable = false)
    private int trialDays = 14;

    @Column(nullable = false)
    private boolean active = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public int getMonthlyPriceCents() { return monthlyPriceCents; }
    public void setMonthlyPriceCents(int monthlyPriceCents) { this.monthlyPriceCents = monthlyPriceCents; }
    public int getAnnualPriceCents() { return annualPriceCents; }
    public void setAnnualPriceCents(int annualPriceCents) { this.annualPriceCents = annualPriceCents; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public int getMaxUsers() { return maxUsers; }
    public void setMaxUsers(int maxUsers) { this.maxUsers = maxUsers; }
    public int getMaxJobs() { return maxJobs; }
    public void setMaxJobs(int maxJobs) { this.maxJobs = maxJobs; }
    public int getMaxCandidates() { return maxCandidates; }
    public void setMaxCandidates(int maxCandidates) { this.maxCandidates = maxCandidates; }
    public int getMaxInterviewsPerMonth() { return maxInterviewsPerMonth; }
    public void setMaxInterviewsPerMonth(int maxInterviewsPerMonth) { this.maxInterviewsPerMonth = maxInterviewsPerMonth; }
    public int getMaxAssessments() { return maxAssessments; }
    public void setMaxAssessments(int maxAssessments) { this.maxAssessments = maxAssessments; }
    public int getMaxAiCalls() { return maxAiCalls; }
    public void setMaxAiCalls(int maxAiCalls) { this.maxAiCalls = maxAiCalls; }
    public int getMaxStorageMb() { return maxStorageMb; }
    public void setMaxStorageMb(int maxStorageMb) { this.maxStorageMb = maxStorageMb; }
    public String getFeatures() { return features; }
    public void setFeatures(String features) { this.features = features; }
    public int getTrialDays() { return trialDays; }
    public void setTrialDays(int trialDays) { this.trialDays = trialDays; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
