package com.hireflow.platform.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "release_records")
public class ReleaseRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String version;

    @Column(nullable = false, length = 40)
    private String environment;

    @Column(name = "git_sha", length = 80)
    private String gitSha;

    @Column(nullable = false, length = 30)
    private String status = "DEPLOYED";

    @Column(name = "smoke_test_passed", nullable = false)
    private boolean smokeTestPassed = true;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "deployed_by", nullable = false)
    private String deployedBy;

    @Column(name = "deployed_at", nullable = false)
    private Instant deployedAt = Instant.now();

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getEnvironment() { return environment; }
    public void setEnvironment(String environment) { this.environment = environment; }
    public String getGitSha() { return gitSha; }
    public void setGitSha(String gitSha) { this.gitSha = gitSha; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isSmokeTestPassed() { return smokeTestPassed; }
    public void setSmokeTestPassed(boolean smokeTestPassed) { this.smokeTestPassed = smokeTestPassed; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getDeployedBy() { return deployedBy; }
    public void setDeployedBy(String deployedBy) { this.deployedBy = deployedBy; }
    public Instant getDeployedAt() { return deployedAt; }
    public void setDeployedAt(Instant deployedAt) { this.deployedAt = deployedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
