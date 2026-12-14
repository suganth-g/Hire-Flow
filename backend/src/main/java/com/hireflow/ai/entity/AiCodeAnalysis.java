package com.hireflow.ai.entity;

import com.hireflow.coding.entity.CodeSubmission;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "ai_code_analyses")
public class AiCodeAnalysis {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submission_id", nullable = false, unique = true)
    private CodeSubmission submission;

    @Column(name = "code_quality_summary", nullable = false, columnDefinition = "TEXT")
    private String codeQualitySummary;

    @Column(name = "time_complexity", length = 100)
    private String timeComplexity;

    @Column(name = "space_complexity", length = 100)
    private String spaceComplexity;

    @Column(name = "test_analysis", columnDefinition = "TEXT")
    private String testAnalysis;

    @Column(name = "suggested_improvements", columnDefinition = "TEXT")
    private String suggestedImprovements;

    @Column(name = "ai_generated", nullable = false)
    private boolean aiGenerated = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public CodeSubmission getSubmission() { return submission; }
    public void setSubmission(CodeSubmission submission) { this.submission = submission; }
    public String getCodeQualitySummary() { return codeQualitySummary; }
    public void setCodeQualitySummary(String codeQualitySummary) { this.codeQualitySummary = codeQualitySummary; }
    public String getTimeComplexity() { return timeComplexity; }
    public void setTimeComplexity(String timeComplexity) { this.timeComplexity = timeComplexity; }
    public String getSpaceComplexity() { return spaceComplexity; }
    public void setSpaceComplexity(String spaceComplexity) { this.spaceComplexity = spaceComplexity; }
    public String getTestAnalysis() { return testAnalysis; }
    public void setTestAnalysis(String testAnalysis) { this.testAnalysis = testAnalysis; }
    public String getSuggestedImprovements() { return suggestedImprovements; }
    public void setSuggestedImprovements(String suggestedImprovements) { this.suggestedImprovements = suggestedImprovements; }
    public boolean isAiGenerated() { return aiGenerated; }
    public void setAiGenerated(boolean aiGenerated) { this.aiGenerated = aiGenerated; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
