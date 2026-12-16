package com.hireflow.billing.entity;

import com.hireflow.enterprise.entity.Organization;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "organization_subscriptions")
public class OrganizationSubscription {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false, unique = true)
    private Organization organization;

    @Column(name = "plan_name", nullable = false, length = 50)
    private String planName = "STARTER";

    @Column(name = "plan_code", length = 50)
    private String planCode = "STARTER";

    @Column(nullable = false, length = 30)
    private String status = "ACTIVE";

    @Column(name = "billing_cycle", length = 20)
    private String billingCycle = "MONTHLY";

    @Column(name = "trial_ends_at")
    private Instant trialEndsAt;

    @Column(name = "current_period_start")
    private Instant currentPeriodStart;

    @Column(name = "current_period_end")
    private Instant currentPeriodEnd;

    @Column(name = "grace_period_ends_at")
    private Instant gracePeriodEndsAt;

    @Column(name = "cancel_at_period_end", nullable = false)
    private boolean cancelAtPeriodEnd = false;

    @Column(name = "max_users", nullable = false)
    private int maxUsers = 25;

    @Column(name = "max_jobs", nullable = false)
    private int maxJobs = 10;

    @Column(name = "max_candidates", nullable = false)
    private int maxCandidates = 250;

    @Column(name = "max_interviews_per_month", nullable = false)
    private int maxInterviewsPerMonth = 50;

    @Column(name = "max_assessments", nullable = false)
    private int maxAssessments = 25;

    @Column(name = "max_ai_calls", nullable = false)
    private int maxAiCalls = 100;

    @Column(name = "max_storage_mb", nullable = false)
    private int maxStorageMb = 2048;

    @Column(name = "gateway_customer_id", length = 150)
    private String gatewayCustomerId;

    @Column(name = "gateway_subscription_id", length = 150)
    private String gatewaySubscriptionId;

    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Organization getOrganization() { return organization; }
    public void setOrganization(Organization organization) { this.organization = organization; }
    public String getPlanName() { return planName; }
    public void setPlanName(String planName) { this.planName = planName; }
    public String getPlanCode() { return planCode; }
    public void setPlanCode(String planCode) { this.planCode = planCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getBillingCycle() { return billingCycle; }
    public void setBillingCycle(String billingCycle) { this.billingCycle = billingCycle; }
    public Instant getTrialEndsAt() { return trialEndsAt; }
    public void setTrialEndsAt(Instant trialEndsAt) { this.trialEndsAt = trialEndsAt; }
    public Instant getCurrentPeriodStart() { return currentPeriodStart; }
    public void setCurrentPeriodStart(Instant currentPeriodStart) { this.currentPeriodStart = currentPeriodStart; }
    public Instant getCurrentPeriodEnd() { return currentPeriodEnd; }
    public void setCurrentPeriodEnd(Instant currentPeriodEnd) { this.currentPeriodEnd = currentPeriodEnd; }
    public Instant getGracePeriodEndsAt() { return gracePeriodEndsAt; }
    public void setGracePeriodEndsAt(Instant gracePeriodEndsAt) { this.gracePeriodEndsAt = gracePeriodEndsAt; }
    public boolean isCancelAtPeriodEnd() { return cancelAtPeriodEnd; }
    public void setCancelAtPeriodEnd(boolean cancelAtPeriodEnd) { this.cancelAtPeriodEnd = cancelAtPeriodEnd; }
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
    public String getGatewayCustomerId() { return gatewayCustomerId; }
    public void setGatewayCustomerId(String gatewayCustomerId) { this.gatewayCustomerId = gatewayCustomerId; }
    public String getGatewaySubscriptionId() { return gatewaySubscriptionId; }
    public void setGatewaySubscriptionId(String gatewaySubscriptionId) { this.gatewaySubscriptionId = gatewaySubscriptionId; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
