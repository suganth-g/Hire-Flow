package com.hireflow.ai.entity;

import com.hireflow.auth.entity.User;
import com.hireflow.common.entity.BaseEntity;
import com.hireflow.interview.entity.Interview;
import jakarta.persistence.*;

@Entity
@Table(name = "ai_interview_summaries")
public class AiInterviewSummary extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interview_id", nullable = false)
    private Interview interview;

    @Column(nullable = false)
    private int version = 1;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String overview;

    @Column(name = "topics_discussed", columnDefinition = "TEXT")
    private String topicsDiscussed;

    @Column(name = "technical_strengths", columnDefinition = "TEXT")
    private String technicalStrengths;

    @Column(name = "improvement_areas", columnDefinition = "TEXT")
    private String improvementAreas;

    @Column(name = "recommended_next_steps", columnDefinition = "TEXT")
    private String recommendedNextSteps;

    @Column(name = "ai_generated", nullable = false)
    private boolean aiGenerated = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "edited_by")
    private User editedBy;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Interview getInterview() { return interview; }
    public void setInterview(Interview interview) { this.interview = interview; }
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
    public String getOverview() { return overview; }
    public void setOverview(String overview) { this.overview = overview; }
    public String getTopicsDiscussed() { return topicsDiscussed; }
    public void setTopicsDiscussed(String topicsDiscussed) { this.topicsDiscussed = topicsDiscussed; }
    public String getTechnicalStrengths() { return technicalStrengths; }
    public void setTechnicalStrengths(String technicalStrengths) { this.technicalStrengths = technicalStrengths; }
    public String getImprovementAreas() { return improvementAreas; }
    public void setImprovementAreas(String improvementAreas) { this.improvementAreas = improvementAreas; }
    public String getRecommendedNextSteps() { return recommendedNextSteps; }
    public void setRecommendedNextSteps(String recommendedNextSteps) { this.recommendedNextSteps = recommendedNextSteps; }
    public boolean isAiGenerated() { return aiGenerated; }
    public void setAiGenerated(boolean aiGenerated) { this.aiGenerated = aiGenerated; }
    public User getEditedBy() { return editedBy; }
    public void setEditedBy(User editedBy) { this.editedBy = editedBy; }
}
