package com.hireflow.coding.entity;

import com.hireflow.auth.entity.User;
import jakarta.persistence.*;

@Entity
@Table(name = "contest_rankings")
public class ContestRanking {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contest_id", nullable = false)
    private Contest contest;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "total_points", nullable = false)
    private int totalPoints = 0;

    @Column(name = "problems_solved", nullable = false)
    private int problemsSolved = 0;

    @Column(name = "penalty_seconds", nullable = false)
    private long penaltySeconds = 0L;

    @Column(name = "rank_position", nullable = false)
    private int rankPosition = 0;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Contest getContest() { return contest; }
    public void setContest(Contest contest) { this.contest = contest; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public int getTotalPoints() { return totalPoints; }
    public void setTotalPoints(int totalPoints) { this.totalPoints = totalPoints; }
    public int getProblemsSolved() { return problemsSolved; }
    public void setProblemsSolved(int problemsSolved) { this.problemsSolved = problemsSolved; }
    public long getPenaltySeconds() { return penaltySeconds; }
    public void setPenaltySeconds(long penaltySeconds) { this.penaltySeconds = penaltySeconds; }
    public int getRankPosition() { return rankPosition; }
    public void setRankPosition(int rankPosition) { this.rankPosition = rankPosition; }
}
