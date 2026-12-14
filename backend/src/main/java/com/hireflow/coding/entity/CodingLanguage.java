package com.hireflow.coding.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "coding_languages")
public class CodingLanguage extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String name;

    @Column(name = "monaco_id", nullable = false, length = 50)
    private String monacoId;

    @Column(name = "judge0_id", nullable = false)
    private int judge0Id;

    @Column(nullable = false, length = 50)
    private String version;

    @Column(name = "default_template", nullable = false, columnDefinition = "TEXT")
    private String defaultTemplate;

    @Column(name = "time_limit_ms", nullable = false)
    private int timeLimitMs = 2000;

    @Column(name = "memory_limit_kb", nullable = false)
    private int memoryLimitKb = 262144;

    @Column(nullable = false)
    private boolean enabled = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getMonacoId() { return monacoId; }
    public void setMonacoId(String monacoId) { this.monacoId = monacoId; }
    public int getJudge0Id() { return judge0Id; }
    public void setJudge0Id(int judge0Id) { this.judge0Id = judge0Id; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getDefaultTemplate() { return defaultTemplate; }
    public void setDefaultTemplate(String defaultTemplate) { this.defaultTemplate = defaultTemplate; }
    public int getTimeLimitMs() { return timeLimitMs; }
    public void setTimeLimitMs(int timeLimitMs) { this.timeLimitMs = timeLimitMs; }
    public int getMemoryLimitKb() { return memoryLimitKb; }
    public void setMemoryLimitKb(int memoryLimitKb) { this.memoryLimitKb = memoryLimitKb; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
