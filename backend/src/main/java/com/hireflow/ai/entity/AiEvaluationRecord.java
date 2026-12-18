package com.hireflow.ai.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "ai_evaluation_records")
public class AiEvaluationRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id")
    private Long organizationId;

    @Column(name = "model_name", nullable = false, length = 100)
    private String modelName;

    @Column(name = "task_type", nullable = false, length = 80)
    private String taskType;

    @Column(name = "evaluator_email", nullable = false)
    private String evaluatorEmail;

    @Column(name = "accuracy_rating", nullable = false)
    private int accuracyRating;

    @Column(name = "fairness_check_passed", nullable = false)
    private boolean fairnessCheckPassed = true;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }
    public String getTaskType() { return taskType; }
    public void setTaskType(String taskType) { this.taskType = taskType; }
    public String getEvaluatorEmail() { return evaluatorEmail; }
    public void setEvaluatorEmail(String evaluatorEmail) { this.evaluatorEmail = evaluatorEmail; }
    public int getAccuracyRating() { return accuracyRating; }
    public void setAccuracyRating(int accuracyRating) { this.accuracyRating = accuracyRating; }
    public boolean isFairnessCheckPassed() { return fairnessCheckPassed; }
    public void setFairnessCheckPassed(boolean fairnessCheckPassed) { this.fairnessCheckPassed = fairnessCheckPassed; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
