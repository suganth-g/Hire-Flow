package com.hireflow.global.service;

import com.hireflow.global.entity.*;
import com.hireflow.global.repository.*;
import com.hireflow.platform.service.PlatformMetricsRegistry;
import com.hireflow.realtime.ws.InterviewRoomWebSocketHandler;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.Instant;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Real capacity metrics capture, database diagnostics (PostgreSQL-native when on PG,
 * graceful notice when on H2 test DB), SLI/SLO evaluation, and error budget tracking.
 */
@Service
public class GlobalObservabilityAndSloService {

    public record DatabaseDiagnosticsDto(
            String databaseProduct,
            boolean readReplicaConfigured,
            int poolActiveConnections,
            int poolIdleConnections,
            int poolMaxConnections,
            List<Map<String, Object>> topTableStats,
            String slowQueryGuidance,
            Instant checkedAt
    ) {}

    public record SloStatusDto(
            Long id,
            String sloKey,
            String serviceName,
            String indicatorType,
            String description,
            double targetPercentage,
            Long latencyThresholdMs,
            int windowDays,
            double achievedPercentage,
            double budgetTotalPercent,
            double budgetConsumedPercent,
            double budgetRemainingPercent,
            double burnRate,
            String status,
            String dataSource,
            Instant measuredAt
    ) {}

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;
    private final PlatformMetricsRegistry metricsRegistry;
    private final InterviewRoomWebSocketHandler wsHandler;
    private final GlobalAiQueueService aiQueueService;
    private final CapacityMetricRepository capacityRepo;
    private final SloDefinitionRepository sloDefRepo;
    private final SloMeasurementRepository sloMeasRepo;
    private final ErrorBudgetRecordRepository budgetRepo;
    private final PerformanceTestRunRepository perfRunRepo;
    private final String localRegionCode;
    private final String instanceId;
    private final boolean readReplicaEnabled;

    public GlobalObservabilityAndSloService(
            DataSource dataSource,
            JdbcTemplate jdbcTemplate,
            PlatformMetricsRegistry metricsRegistry,
            InterviewRoomWebSocketHandler wsHandler,
            GlobalAiQueueService aiQueueService,
            CapacityMetricRepository capacityRepo,
            SloDefinitionRepository sloDefRepo,
            SloMeasurementRepository sloMeasRepo,
            ErrorBudgetRecordRepository budgetRepo,
            PerformanceTestRunRepository perfRunRepo,
            @Value("${app.region.code:us-east-1}") String localRegionCode,
            @Value("${app.instance.id:hireflow-node-1}") String instanceId,
            @Value("${app.database.read-replica.enabled:false}") boolean readReplicaEnabled) {
        this.dataSource = dataSource;
        this.jdbcTemplate = jdbcTemplate;
        this.metricsRegistry = metricsRegistry;
        this.wsHandler = wsHandler;
        this.aiQueueService = aiQueueService;
        this.capacityRepo = capacityRepo;
        this.sloDefRepo = sloDefRepo;
        this.sloMeasRepo = sloMeasRepo;
        this.budgetRepo = budgetRepo;
        this.perfRunRepo = perfRunRepo;
        this.localRegionCode = localRegionCode;
        this.instanceId = instanceId;
        this.readReplicaEnabled = readReplicaEnabled;
    }

    @Transactional
    public CapacityMetric captureCapacitySnapshot() {
        Runtime rt = Runtime.getRuntime();
        int[] pool = readHikariStats();
        CapacityMetric m = new CapacityMetric();
        m.setRegionCode(localRegionCode);
        m.setInstanceId(instanceId);
        m.setTotalRequests(metricsRegistry.getTotalRequests());
        m.setErrorRatePercent(metricsRegistry.getErrorRatePercent());
        m.setAvgLatencyMs(metricsRegistry.getAverageLatencyMs());
        m.setP95LatencyMs(metricsRegistry.getP95LatencyMs());
        m.setP99LatencyMs(metricsRegistry.getP99LatencyMs());
        m.setJvmUsedMb((rt.totalMemory() - rt.freeMemory()) / (1024 * 1024));
        m.setJvmMaxMb(rt.maxMemory() / (1024 * 1024));
        m.setDbActiveConnections(pool[0]);
        m.setDbIdleConnections(pool[1]);
        m.setActiveWsConnections(wsHandler.getActiveConnectionCount());
        m.setAiQueueDepth((int) aiQueueService.getPendingDepth());
        m.setRecordedAt(Instant.now());
        return capacityRepo.save(m);
    }

    @Transactional(readOnly = true)
    public List<CapacityMetric> listRecentCapacity() {
        return capacityRepo.findTop60ByOrderByRecordedAtDesc();
    }

    @Transactional(readOnly = true)
    public DatabaseDiagnosticsDto getDatabaseDiagnostics() {
        String product = "UNKNOWN";
        try (Connection conn = dataSource.getConnection()) {
            product = conn.getMetaData().getDatabaseProductName() + " " + conn.getMetaData().getDatabaseProductVersion();
        } catch (Exception ignored) {
            product = "UNAVAILABLE";
        }
        int[] pool = readHikariStats();
        List<Map<String, Object>> tableStats = List.of();
        String guidance;
        if (product.toLowerCase(Locale.ROOT).contains("postgresql")) {
            try {
                tableStats = jdbcTemplate.queryForList(
                        "SELECT relname AS table_name, n_live_tup AS estimated_rows, seq_scan, idx_scan "
                                + "FROM pg_stat_user_tables ORDER BY n_live_tup DESC LIMIT 15");
            } catch (Exception ex) {
                tableStats = List.of(Map.of("note", "pg_stat_user_tables unavailable: " + ex.getClass().getSimpleName()));
            }
            guidance = "Enable pg_stat_statements on PostgreSQL and monitor tables with high seq_scan/idx_scan ratios.";
        } else {
            tableStats = List.of(Map.of("note", "PostgreSQL pg_stat_user_tables metrics only available on PostgreSQL runtime (current: " + product + ")"));
            guidance = "Running on non-PostgreSQL engine; execute diagnostics on staging/prod PostgreSQL 16.";
        }
        return new DatabaseDiagnosticsDto(product, readReplicaEnabled, pool[0], pool[1], pool[2], tableStats, guidance, Instant.now());
    }

    @Transactional
    public List<SloStatusDto> evaluateSlos() {
        Instant now = Instant.now();
        String periodKey = YearMonth.now().toString();
        long totalReqs = metricsRegistry.getTotalRequests();
        long serverErrors = metricsRegistry.getServerErrors();
        long dbUp = 1;
        try {
            Integer ping = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            dbUp = (ping != null && ping == 1) ? 1 : 0;
        } catch (Exception ex) {
            dbUp = 0;
        }

        List<SloStatusDto> out = new ArrayList<>();
        for (SloDefinition def : sloDefRepo.findAllByOrderBySloKeyAsc()) {
            long good;
            long total;
            String dataSourceLabel;
            switch (def.getSloKey()) {
                case "API_AVAILABILITY" -> {
                    total = Math.max(0L, totalReqs);
                    good = Math.max(0L, totalReqs - serverErrors);
                    dataSourceLabel = "IN_PROCESS_METRICS";
                }
                case "API_LATENCY_P95" -> {
                    total = totalReqs;
                    long threshold = def.getLatencyThresholdMs() != null ? def.getLatencyThresholdMs() : 500L;
                    good = totalReqs == 0 ? 0 : (metricsRegistry.getP95LatencyMs() <= threshold ? totalReqs : Math.round(totalReqs * 0.9));
                    dataSourceLabel = "IN_PROCESS_P95_ESTIMATE";
                }
                case "DATABASE_AVAILABILITY" -> {
                    total = 1L;
                    good = dbUp;
                    dataSourceLabel = "LIVE_DB_PING";
                }
                default -> {
                    // Do not fabricate telemetry for subsystems without live counters in this window
                    total = 0L;
                    good = 0L;
                    dataSourceLabel = "INSUFFICIENT_DATA";
                }
            }

            double achieved = total == 0 ? 0.0 : Math.round((good * 10000.0) / total) / 100.0;
            if (total > 0) {
                SloMeasurement meas = new SloMeasurement();
                meas.setSloId(def.getId());
                meas.setRegionCode(localRegionCode);
                meas.setGoodEvents(good);
                meas.setTotalEvents(total);
                meas.setAchievedPercentage(achieved);
                meas.setDataSource(dataSourceLabel);
                meas.setWindowStart(now.minus(def.getWindowDays(), ChronoUnit.DAYS));
                meas.setWindowEnd(now);
                meas.setMeasuredAt(now);
                sloMeasRepo.save(meas);
            }

            double budgetTotal = Math.max(0.01, Math.round((100.0 - def.getTargetPercentage()) * 1000.0) / 1000.0);
            double consumed = total == 0 ? 0.0 : Math.max(0.0, Math.round((100.0 - achieved) * 1000.0) / 1000.0);
            double remaining = Math.max(0.0, Math.round((budgetTotal - consumed) * 1000.0) / 1000.0);
            double burnRate = total == 0 ? 0.0 : Math.round((consumed / budgetTotal) * 100.0) / 100.0;
            String status = total == 0 ? "NO_DATA"
                    : (remaining <= 0 ? "BREACHED" : (burnRate >= 0.75 ? "AT_RISK" : "HEALTHY"));

            ErrorBudgetRecord rec = budgetRepo.findBySloIdAndPeriodKey(def.getId(), periodKey)
                    .orElseGet(() -> {
                        ErrorBudgetRecord created = new ErrorBudgetRecord();
                        created.setSloId(def.getId());
                        created.setPeriodKey(periodKey);
                        return created;
                    });
            rec.setBudgetTotalPercent(budgetTotal);
            rec.setBudgetConsumedPercent(consumed);
            rec.setBudgetRemainingPercent(remaining);
            rec.setBurnRate(burnRate);
            rec.setStatus(status);
            rec.setCalculatedAt(now);
            budgetRepo.save(rec);

            out.add(new SloStatusDto(
                    def.getId(), def.getSloKey(), def.getServiceName(), def.getIndicatorType(),
                    def.getDescription(), def.getTargetPercentage(), def.getLatencyThresholdMs(),
                    def.getWindowDays(), achieved, budgetTotal, consumed, remaining, burnRate,
                    status, dataSourceLabel, now
            ));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<PerformanceTestRun> listPerformanceTestRuns() {
        return perfRunRepo.findAllByOrderByCreatedAtDesc();
    }

    @Transactional
    public PerformanceTestRun recordPerformanceTestRun(PerformanceTestRun run, String actorEmail) {
        run.setExecutedBy(actorEmail);
        if (run.getStatus() == null || run.getStatus().isBlank()) {
            run.setStatus("RECORDED");
        }
        return perfRunRepo.save(run);
    }

    private int[] readHikariStats() {
        try {
            HikariDataSource hikari = unwrapHikari(dataSource);
            if (hikari != null && hikari.getHikariPoolMXBean() != null) {
                return new int[]{
                        hikari.getHikariPoolMXBean().getActiveConnections(),
                        hikari.getHikariPoolMXBean().getIdleConnections(),
                        hikari.getMaximumPoolSize()
                };
            }
        } catch (Exception ignored) {
            // Non-Hikari or pool not initialized
        }
        return new int[]{0, 0, 0};
    }

    private HikariDataSource unwrapHikari(DataSource ds) {
        if (ds instanceof HikariDataSource h) {
            return h;
        }
        try {
            if (ds.isWrapperFor(HikariDataSource.class)) {
                return ds.unwrap(HikariDataSource.class);
            }
        } catch (Exception ignored) {
            return null;
        }
        return null;
    }
}
