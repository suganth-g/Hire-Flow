package com.hireflow.ai.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "ai_organization_limits")
public class AiOrganizationLimit {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false, unique = true)
    private Long organizationId;

    @Column(name = "ai_enabled", nullable = false)
    private boolean aiEnabled = true;

    @Column(name = "monthly_call_limit", nullable = false)
    private int monthlyCallLimit = 1000;

    @Column(name = "monthly_token_limit", nullable = false)
    private int monthlyTokenLimit = 2000000;

    @Column(name = "allow_external_provider", nullable = false)
    private boolean allowExternalProvider = true;

    @Column(name = "data_minimization_enabled", nullable = false)
    private boolean dataMinimizationEnabled = true;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public boolean isAiEnabled() { return aiEnabled; }
    public void setAiEnabled(boolean aiEnabled) { this.aiEnabled = aiEnabled; }
    public int getMonthlyCallLimit() { return monthlyCallLimit; }
    public void setMonthlyCallLimit(int monthlyCallLimit) { this.monthlyCallLimit = monthlyCallLimit; }
    public int getMonthlyTokenLimit() { return monthlyTokenLimit; }
    public void setMonthlyTokenLimit(int monthlyTokenLimit) { this.monthlyTokenLimit = monthlyTokenLimit; }
    public boolean isAllowExternalProvider() { return allowExternalProvider; }
    public void setAllowExternalProvider(boolean allowExternalProvider) { this.allowExternalProvider = allowExternalProvider; }
    public boolean isDataMinimizationEnabled() { return dataMinimizationEnabled; }
    public void setDataMinimizationEnabled(boolean dataMinimizationEnabled) { this.dataMinimizationEnabled = dataMinimizationEnabled; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
