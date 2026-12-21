package com.hireflow.global.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "slo_measurements")
public class SloMeasurement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "slo_id", nullable = false)
    private Long sloId;

    @Column(name = "region_code", nullable = false, length = 40)
    private String regionCode = "us-east-1";

    @Column(name = "good_events", nullable = false)
    private long goodEvents = 0L;

    @Column(name = "total_events", nullable = false)
    private long totalEvents = 0L;

    @Column(name = "achieved_percentage", nullable = false)
    private double achievedPercentage = 0.0;

    @Column(name = "data_source", nullable = false, length = 60)
    private String dataSource = "IN_PROCESS_REGISTRY";

    @Column(name = "window_start", nullable = false)
    private Instant windowStart;

    @Column(name = "window_end", nullable = false)
    private Instant windowEnd;

    @Column(name = "measured_at", nullable = false)
    private Instant measuredAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSloId() { return sloId; }
    public void setSloId(Long sloId) { this.sloId = sloId; }
    public String getRegionCode() { return regionCode; }
    public void setRegionCode(String regionCode) { this.regionCode = regionCode; }
    public long getGoodEvents() { return goodEvents; }
    public void setGoodEvents(long goodEvents) { this.goodEvents = goodEvents; }
    public long getTotalEvents() { return totalEvents; }
    public void setTotalEvents(long totalEvents) { this.totalEvents = totalEvents; }
    public double getAchievedPercentage() { return achievedPercentage; }
    public void setAchievedPercentage(double achievedPercentage) { this.achievedPercentage = achievedPercentage; }
    public String getDataSource() { return dataSource; }
    public void setDataSource(String dataSource) { this.dataSource = dataSource; }
    public Instant getWindowStart() { return windowStart; }
    public void setWindowStart(Instant windowStart) { this.windowStart = windowStart; }
    public Instant getWindowEnd() { return windowEnd; }
    public void setWindowEnd(Instant windowEnd) { this.windowEnd = windowEnd; }
    public Instant getMeasuredAt() { return measuredAt; }
    public void setMeasuredAt(Instant measuredAt) { this.measuredAt = measuredAt; }
}
