package com.hireflow.coding.entity;

import com.hireflow.auth.entity.User;
import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "code_submissions")
public class CodeSubmission extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "problem_id", nullable = false)
    private CodingProblem problem;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "language_id", nullable = false)
    private CodingLanguage language;

    @Column(name = "source_code", nullable = false, columnDefinition = "TEXT")
    private String sourceCode;

    @Column(nullable = false, length = 40)
    private String status = "PENDING";

    @Column(nullable = false, length = 40)
    private String verdict = "PENDING";

    @Column(nullable = false)
    private int score = 0;

    @Column(name = "passed_cases", nullable = false)
    private int passedCases = 0;

    @Column(name = "total_cases", nullable = false)
    private int totalCases = 0;

    @Column(name = "execution_time_ms")
    private Long executionTimeMs = 0L;

    @Column(name = "memory_used_kb")
    private Long memoryUsedKb = 0L;

    @Column(name = "compile_output", columnDefinition = "TEXT")
    private String compileOutput;

    @Column(columnDefinition = "TEXT")
    private String stderr;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public CodingProblem getProblem() { return problem; }
    public void setProblem(CodingProblem problem) { this.problem = problem; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public CodingLanguage getLanguage() { return language; }
    public void setLanguage(CodingLanguage language) { this.language = language; }
    public String getSourceCode() { return sourceCode; }
    public void setSourceCode(String sourceCode) { this.sourceCode = sourceCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getVerdict() { return verdict; }
    public void setVerdict(String verdict) { this.verdict = verdict; }
    public int getScore() { return score; }
    public void setScore(int score) { this.score = score; }
    public int getPassedCases() { return passedCases; }
    public void setPassedCases(int passedCases) { this.passedCases = passedCases; }
    public int getTotalCases() { return totalCases; }
    public void setTotalCases(int totalCases) { this.totalCases = totalCases; }
    public Long getExecutionTimeMs() { return executionTimeMs; }
    public void setExecutionTimeMs(Long executionTimeMs) { this.executionTimeMs = executionTimeMs; }
    public Long getMemoryUsedKb() { return memoryUsedKb; }
    public void setMemoryUsedKb(Long memoryUsedKb) { this.memoryUsedKb = memoryUsedKb; }
    public String getCompileOutput() { return compileOutput; }
    public void setCompileOutput(String compileOutput) { this.compileOutput = compileOutput; }
    public String getStderr() { return stderr; }
    public void setStderr(String stderr) { this.stderr = stderr; }
}
