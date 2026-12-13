package com.hireflow.assessment.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "questions")
public class Question extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_id", nullable = false)
    private Assessment assessment;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "input_example", columnDefinition = "TEXT")
    private String inputExample;

    @Column(name = "output_example", columnDefinition = "TEXT")
    private String outputExample;

    @Column(columnDefinition = "TEXT")
    private String constraints;

    @Column(nullable = false)
    private int points = 100;

    @Column(name = "order_index", nullable = false)
    private int orderIndex = 0;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Assessment getAssessment() { return assessment; }
    public void setAssessment(Assessment assessment) { this.assessment = assessment; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getInputExample() { return inputExample; }
    public void setInputExample(String inputExample) { this.inputExample = inputExample; }
    public String getOutputExample() { return outputExample; }
    public void setOutputExample(String outputExample) { this.outputExample = outputExample; }
    public String getConstraints() { return constraints; }
    public void setConstraints(String constraints) { this.constraints = constraints; }
    public int getPoints() { return points; }
    public void setPoints(int points) { this.points = points; }
    public int getOrderIndex() { return orderIndex; }
    public void setOrderIndex(int orderIndex) { this.orderIndex = orderIndex; }
}
