package com.hireflow.coding.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "problem_topics")
public class ProblemTopic {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "problem_id", nullable = false)
    private CodingProblem problem;

    @Column(nullable = false, length = 80)
    private String topic;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public CodingProblem getProblem() { return problem; }
    public void setProblem(CodingProblem problem) { this.problem = problem; }
    public String getTopic() { return topic; }
    public void setTopic(String topic) { this.topic = topic; }
}
