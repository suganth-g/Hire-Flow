package com.hireflow.ai.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "coding_ai_analyses")
public class CodingAiAnalysis {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "submission_id")
    private Long submissionId;

    @Column(name = "problem_id")
    private Long problemId;

    @Column(name = "organization_id")
    private Long organizationId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "analysis_type", nullable = false, length = 40)
    private String analysisType;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "time_complexity", length = 100)
    private String timeComplexity;

    @Column(name = "space_complexity", length = 100)
    private String spaceComplexity;

    @Column(name = "debugging_hints", columnDefinition = "TEXT")
    private String debuggingHints;

    @Column(name = "test_case_suggestions", columnDefinition = "TEXT")
    private String testCaseSuggestions;

    @Column(name = "edge_cases", columnDefinition = "TEXT")
    private String edgeCases;

    @Column(name = "hidden_tests_protected", nullable = false)
    private boolean hiddenTestsProtected = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSubmissionId() { return submissionId; }
    public void setSubmissionId(Long submissionId) { this.submissionId = submissionId; }
    public Long getProblemId() { return problemId; }
    public void setProblemId(Long problemId) { this.problemId = problemId; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getAnalysisType() { return analysisType; }
    public void setAnalysisType(String analysisType) { this.analysisType = analysisType; }
    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
    public String getTimeComplexity() { return timeComplexity; }
    public void setTimeComplexity(String timeComplexity) { this.timeComplexity = timeComplexity; }
    public String getSpaceComplexity() { return spaceComplexity; }
    public void setSpaceComplexity(String spaceComplexity) { this.spaceComplexity = spaceComplexity; }
    public String getDebuggingHints() { return debuggingHints; }
    public void setDebuggingHints(String debuggingHints) { this.debuggingHints = debuggingHints; }
    public String getTestCaseSuggestions() { return testCaseSuggestions; }
    public void setTestCaseSuggestions(String testCaseSuggestions) { this.testCaseSuggestions = testCaseSuggestions; }
    public String getEdgeCases() { return edgeCases; }
    public void setEdgeCases(String edgeCases) { this.edgeCases = edgeCases; }
    public boolean isHiddenTestsProtected() { return hiddenTestsProtected; }
    public void setHiddenTestsProtected(boolean hiddenTestsProtected) { this.hiddenTestsProtected = hiddenTestsProtected; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
