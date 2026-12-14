package com.hireflow.coding.entity;

import com.hireflow.auth.entity.User;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "user_problem_progress")
public class UserProblemProgress {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "problem_id", nullable = false)
    private CodingProblem problem;

    @Column(nullable = false, length = 30)
    private String status = "ATTEMPTED";

    @Column(name = "best_score", nullable = false)
    private int bestScore = 0;

    @Column(nullable = false)
    private int attempts = 1;

    @Column(name = "last_submitted_at", nullable = false)
    private Instant lastSubmittedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public CodingProblem getProblem() { return problem; }
    public void setProblem(CodingProblem problem) { this.problem = problem; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getBestScore() { return bestScore; }
    public void setBestScore(int bestScore) { this.bestScore = bestScore; }
    public int getAttempts() { return attempts; }
    public void setAttempts(int attempts) { this.attempts = attempts; }
    public Instant getLastSubmittedAt() { return lastSubmittedAt; }
    public void setLastSubmittedAt(Instant lastSubmittedAt) { this.lastSubmittedAt = lastSubmittedAt; }
}
