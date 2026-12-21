package com.hireflow.global.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "error_budget_records")
public class ErrorBudgetRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "slo_id", nullable = false)
    private Long sloId;

    @Column(name = "period_key", nullable = false, length = 20)
    private String periodKey;

    @Column(name = "budget_total_percent", nullable = false)
    private double budgetTotalPercent;

    @Column(name = "budget_consumed_percent", nullable = false)
    private double budgetConsumedPercent = 0.0;

    @Column(name = "budget_remaining_percent", nullable = false)
    private double budgetRemainingPercent;

    @Column(name = "burn_rate", nullable = false)
    private double burnRate = 0.0;

    @Column(nullable = false, length = 30)
    private String status = "HEALTHY";

    @Column(name = "calculated_at", nullable = false)
    private Instant calculatedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSloId() { return sloId; }
    public void setSloId(Long sloId) { this.sloId = sloId; }
    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
    public double getBudgetTotalPercent() { return budgetTotalPercent; }
    public void setBudgetTotalPercent(double budgetTotalPercent) { this.budgetTotalPercent = budgetTotalPercent; }
    public double getBudgetConsumedPercent() { return budgetConsumedPercent; }
    public void setBudgetConsumedPercent(double budgetConsumedPercent) { this.budgetConsumedPercent = budgetConsumedPercent; }
    public double getBudgetRemainingPercent() { return budgetRemainingPercent; }
    public void setBudgetRemainingPercent(double budgetRemainingPercent) { this.budgetRemainingPercent = budgetRemainingPercent; }
    public double getBurnRate() { return burnRate; }
    public void setBurnRate(double burnRate) { this.burnRate = burnRate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getCalculatedAt() { return calculatedAt; }
    public void setCalculatedAt(Instant calculatedAt) { this.calculatedAt = calculatedAt; }
}
