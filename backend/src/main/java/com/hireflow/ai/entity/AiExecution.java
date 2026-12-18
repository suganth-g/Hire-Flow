package com.hireflow.ai.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "ai_executions")
public class AiExecution extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id")
    private Long organizationId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "task_type", nullable = false, length = 80)
    private String taskType;

    @Column(name = "provider_name", nullable = false, length = 60)
    private String providerName;

    @Column(name = "model_name", nullable = false, length = 100)
    private String modelName;

    @Column(name = "prompt_version", nullable = false, length = 40)
    private String promptVersion = "v1";

    @Column(nullable = false, length = 30)
    private String status = "COMPLETED";

    @Column(name = "tokens_used", nullable = false)
    private int tokensUsed = 0;

    @Column(name = "estimated_cost_cents", nullable = false)
    private double estimatedCostCents = 0.0;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs = 0L;

    @Column(name = "output_validated", nullable = false)
    private boolean outputValidated = true;

    @Column(name = "human_approved", nullable = false)
    private boolean humanApproved = false;

    @Column(name = "input_summary", length = 500)
    private String inputSummary;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getTaskType() { return taskType; }
    public void setTaskType(String taskType) { this.taskType = taskType; }
    public String getProviderName() { return providerName; }
    public void setProviderName(String providerName) { this.providerName = providerName; }
    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }
    public String getPromptVersion() { return promptVersion; }
    public void setPromptVersion(String promptVersion) { this.promptVersion = promptVersion; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getTokensUsed() { return tokensUsed; }
    public void setTokensUsed(int tokensUsed) { this.tokensUsed = tokensUsed; }
    public double getEstimatedCostCents() { return estimatedCostCents; }
    public void setEstimatedCostCents(double estimatedCostCents) { this.estimatedCostCents = estimatedCostCents; }
    public long getDurationMs() { return durationMs; }
    public void setDurationMs(long durationMs) { this.durationMs = durationMs; }
    public boolean isOutputValidated() { return outputValidated; }
    public void setOutputValidated(boolean outputValidated) { this.outputValidated = outputValidated; }
    public boolean isHumanApproved() { return humanApproved; }
    public void setHumanApproved(boolean humanApproved) { this.humanApproved = humanApproved; }
    public String getInputSummary() { return inputSummary; }
    public void setInputSummary(String inputSummary) { this.inputSummary = inputSummary; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
}
