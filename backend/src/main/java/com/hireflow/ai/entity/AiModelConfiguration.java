package com.hireflow.ai.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "ai_model_configurations")
public class AiModelConfiguration extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "provider_name", nullable = false, length = 60)
    private String providerName;

    @Column(name = "model_key", nullable = false, unique = true, length = 100)
    private String modelKey;

    @Column(name = "display_name", nullable = false, length = 150)
    private String displayName;

    @Column(name = "cost_per_1k_input_cents", nullable = false)
    private double costPer1kInputCents = 0.015;

    @Column(name = "cost_per_1k_output_cents", nullable = false)
    private double costPer1kOutputCents = 0.06;

    @Column(name = "max_tokens", nullable = false)
    private int maxTokens = 2048;

    @Column(nullable = false)
    private double temperature = 0.3;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "is_default", nullable = false)
    private boolean isDefault = false;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getProviderName() { return providerName; }
    public void setProviderName(String providerName) { this.providerName = providerName; }
    public String getModelKey() { return modelKey; }
    public void setModelKey(String modelKey) { this.modelKey = modelKey; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public double getCostPer1kInputCents() { return costPer1kInputCents; }
    public void setCostPer1kInputCents(double costPer1kInputCents) { this.costPer1kInputCents = costPer1kInputCents; }
    public double getCostPer1kOutputCents() { return costPer1kOutputCents; }
    public void setCostPer1kOutputCents(double costPer1kOutputCents) { this.costPer1kOutputCents = costPer1kOutputCents; }
    public int getMaxTokens() { return maxTokens; }
    public void setMaxTokens(int maxTokens) { this.maxTokens = maxTokens; }
    public double getTemperature() { return temperature; }
    public void setTemperature(double temperature) { this.temperature = temperature; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isDefault() { return isDefault; }
    public void setDefault(boolean aDefault) { isDefault = aDefault; }
}
