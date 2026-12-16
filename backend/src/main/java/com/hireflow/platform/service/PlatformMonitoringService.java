package com.hireflow.platform.service;

import com.hireflow.ai.service.AiGatewayService;
import com.hireflow.billing.service.PaymentGateway;
import com.hireflow.coding.service.Judge0ExecutionService;
import com.hireflow.platform.entity.ServiceHealthRecord;
import com.hireflow.platform.repository.PlatformIncidentRepository;
import com.hireflow.platform.repository.ServiceHealthRecordRepository;
import com.hireflow.realtime.service.LiveKitTokenService;
import com.hireflow.realtime.ws.InterviewRoomWebSocketHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.lang.management.ManagementFactory;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class PlatformMonitoringService {

    public record ServiceProbeDto(String serviceName, String status, long latencyMs, String details, Instant checkedAt) {}

    public record JvmMetricsDto(
            long usedMemoryMb, long maxMemoryMb, int availableProcessors,
            double systemLoadAverage, long uptimeSeconds
    ) {}

    public record SystemHealthDashboardDto(
            String overallStatus,
            String environment,
            String releaseVersion,
            long openIncidents,
            int activeWebSocketConnections,
            int activeInterviewRooms,
            JvmMetricsDto jvm,
            List<ServiceProbeDto> services,
            Instant checkedAt
    ) {}

    public record ApiTrafficMetricsDto(
            long totalRequests,
            long clientErrors4xx,
            long serverErrors5xx,
            double errorRatePercent,
            double averageLatencyMs,
            long p95LatencyMs,
            List<PlatformMetricsRegistry.ErrorTraceDto> recentErrors,
            List<ServiceProbeDto> recentHealthHistory
    ) {}

    private final JdbcTemplate jdbcTemplate;
    private final AiGatewayService aiGatewayService;
    private final Judge0ExecutionService judge0Service;
    private final LiveKitTokenService liveKitTokenService;
    private final EmailService emailService;
    private final PaymentGateway paymentGateway;
    private final PlatformMetricsRegistry metricsRegistry;
    private final InterviewRoomWebSocketHandler wsHandler;
    private final PlatformIncidentRepository incidentRepository;
    private final ServiceHealthRecordRepository healthRecordRepository;

    private final String environment;
    private final String releaseVersion;
    private final boolean redisEnabled;
    private final String redisHost;
    private final int redisPort;
    private final boolean livekitEnabled;
    private final String storageProvider;
    private final Path uploadDir;

    public PlatformMonitoringService(
            JdbcTemplate jdbcTemplate,
            AiGatewayService aiGatewayService,
            Judge0ExecutionService judge0Service,
            LiveKitTokenService liveKitTokenService,
            EmailService emailService,
            PaymentGateway paymentGateway,
            PlatformMetricsRegistry metricsRegistry,
            InterviewRoomWebSocketHandler wsHandler,
            PlatformIncidentRepository incidentRepository,
            ServiceHealthRecordRepository healthRecordRepository,
            @Value("${app.environment:development}") String environment,
            @Value("${app.release.version:1.11.0}") String releaseVersion,
            @Value("${app.redis.enabled:false}") boolean redisEnabled,
            @Value("${app.redis.host:localhost}") String redisHost,
            @Value("${app.redis.port:6379}") int redisPort,
            @Value("${app.livekit.enabled:false}") boolean livekitEnabled,
            @Value("${app.storage.provider:LOCAL}") String storageProvider,
            @Value("${app.upload.dir:uploads}") String uploadDir) {
        this.jdbcTemplate = jdbcTemplate;
        this.aiGatewayService = aiGatewayService;
        this.judge0Service = judge0Service;
        this.liveKitTokenService = liveKitTokenService;
        this.emailService = emailService;
        this.paymentGateway = paymentGateway;
        this.metricsRegistry = metricsRegistry;
        this.wsHandler = wsHandler;
        this.incidentRepository = incidentRepository;
        this.healthRecordRepository = healthRecordRepository;
        this.environment = environment;
        this.releaseVersion = releaseVersion;
        this.redisEnabled = redisEnabled;
        this.redisHost = redisHost;
        this.redisPort = redisPort;
        this.livekitEnabled = livekitEnabled;
        this.storageProvider = storageProvider;
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @Transactional
    public SystemHealthDashboardDto checkAllServices(boolean persistHistory) {
        List<ServiceProbeDto> probes = new ArrayList<>();
        probes.add(probePostgres());
        probes.add(probeRedis());
        probes.add(probeStorage());
        probes.add(probeAi());
        probes.add(probeJudge0());
        probes.add(probeLiveKit());
        probes.add(probeEmail());
        probes.add(probeBillingGateway());

        if (persistHistory) {
            for (ServiceProbeDto p : probes) {
                ServiceHealthRecord rec = new ServiceHealthRecord();
                rec.setServiceName(p.serviceName());
                rec.setStatus(p.status());
                rec.setLatencyMs(p.latencyMs());
                rec.setDetails(p.details());
                rec.setCheckedAt(p.checkedAt());
                healthRecordRepository.save(rec);
            }
        }

        boolean coreDown = probes.stream()
                .anyMatch(p -> ("POSTGRESQL".equals(p.serviceName()) || "FILE_STORAGE".equals(p.serviceName()))
                        && "DOWN".equals(p.status()));
        boolean anyDegraded = probes.stream()
                .anyMatch(p -> "DOWN".equals(p.status()) || "DEGRADED".equals(p.status()));

        String overall = coreDown ? "CRITICAL" : (anyDegraded ? "DEGRADED" : "HEALTHY");
        long openIncidents = incidentRepository.countByStatusNotIn(List.of("RESOLVED", "CLOSED"));

        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        long maxMb = rt.maxMemory() / (1024 * 1024);
        int cpus = rt.availableProcessors();
        double load = ManagementFactory.getOperatingSystemMXBean().getSystemLoadAverage();
        long uptime = ManagementFactory.getRuntimeMXBean().getUptime() / 1000L;

        return new SystemHealthDashboardDto(
                overall, environment, releaseVersion, openIncidents,
                wsHandler.getActiveConnectionCount(), wsHandler.getActiveRoomCount(),
                new JvmMetricsDto(usedMb, maxMb, cpus, load, uptime),
                probes, Instant.now()
        );
    }

    @Transactional(readOnly = true)
    public ApiTrafficMetricsDto getApiTrafficMetrics() {
        List<ServiceProbeDto> history = healthRecordRepository.findTop30ByOrderByCheckedAtDesc().stream()
                .map(r -> new ServiceProbeDto(r.getServiceName(), r.getStatus(), r.getLatencyMs(), r.getDetails(), r.getCheckedAt()))
                .toList();
        return new ApiTrafficMetricsDto(
                metricsRegistry.getTotalRequests(),
                metricsRegistry.getClientErrors(),
                metricsRegistry.getServerErrors(),
                metricsRegistry.getErrorRatePercent(),
                metricsRegistry.getAverageLatencyMs(),
                metricsRegistry.getP95LatencyMs(),
                metricsRegistry.getRecentErrors(),
                history
        );
    }

    private ServiceProbeDto probePostgres() {
        long start = System.currentTimeMillis();
        try {
            Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            long ms = System.currentTimeMillis() - start;
            return new ServiceProbeDto("POSTGRESQL", result != null ? "UP" : "DEGRADED", ms, "Database connection verified", Instant.now());
        } catch (Exception ex) {
            return new ServiceProbeDto("POSTGRESQL", "DOWN", System.currentTimeMillis() - start, "Connection error: " + ex.getClass().getSimpleName(), Instant.now());
        }
    }

    private ServiceProbeDto probeRedis() {
        if (!redisEnabled) {
            return new ServiceProbeDto("REDIS", "NOT_CONFIGURED", 0, "APP_REDIS_ENABLED=false (using database/in-process fallback)", Instant.now());
        }
        long start = System.currentTimeMillis();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(redisHost, redisPort), 1000);
            return new ServiceProbeDto("REDIS", "UP", System.currentTimeMillis() - start, "Redis reachable at " + redisHost + ":" + redisPort, Instant.now());
        } catch (Exception ex) {
            return new ServiceProbeDto("REDIS", "DOWN", System.currentTimeMillis() - start, "Redis unreachable at " + redisHost + ":" + redisPort, Instant.now());
        }
    }

    private ServiceProbeDto probeStorage() {
        long start = System.currentTimeMillis();
        try {
            Files.createDirectories(uploadDir);
            boolean writable = Files.isWritable(uploadDir);
            long freeMb = uploadDir.toFile().getUsableSpace() / (1024 * 1024);
            return new ServiceProbeDto(
                    "FILE_STORAGE",
                    writable ? "UP" : "DOWN",
                    System.currentTimeMillis() - start,
                    "Provider: " + storageProvider + " • Writable: " + writable + " • Free space: " + freeMb + " MB",
                    Instant.now()
            );
        } catch (Exception ex) {
            return new ServiceProbeDto("FILE_STORAGE", "DOWN", System.currentTimeMillis() - start, "Storage path check failed", Instant.now());
        }
    }

    private ServiceProbeDto probeAi() {
        if (!aiGatewayService.isConfigured()) {
            return new ServiceProbeDto("AI_PROVIDER", "NOT_CONFIGURED", 0, "AI_API_KEY not set (decision-support fallback active)", Instant.now());
        }
        if (aiGatewayService.isCircuitOpen()) {
            return new ServiceProbeDto("AI_PROVIDER", "DEGRADED", 0, "Circuit breaker open after repeated transient failures", Instant.now());
        }
        return new ServiceProbeDto("AI_PROVIDER", "UP", 0, "Configured model: " + aiGatewayService.getModel(), Instant.now());
    }

    private ServiceProbeDto probeJudge0() {
        if (!judge0Service.isJudge0Enabled()) {
            return new ServiceProbeDto("JUDGE0", "SANDBOX_FALLBACK", 0, "APP_JUDGE0_ENABLED=false (mock verification fallback)", Instant.now());
        }
        long start = System.currentTimeMillis();
        boolean ok = judge0Service.probeWorkerHealth();
        long ms = System.currentTimeMillis() - start;
        return new ServiceProbeDto(
                "JUDGE0",
                ok ? "UP" : "DOWN",
                ms,
                ok ? "Execution worker reachable" : "Worker unreachable / circuit open",
                Instant.now()
        );
    }

    private ServiceProbeDto probeLiveKit() {
        if (!livekitEnabled) {
            return new ServiceProbeDto("LIVEKIT", "NOT_CONFIGURED", 0, "APP_LIVEKIT_ENABLED=false (P2P/local media mode)", Instant.now());
        }
        long start = System.currentTimeMillis();
        try {
            URI uri = URI.create(liveKitTokenService.getLivekitUrl());
            String host = uri.getHost();
            int port = uri.getPort() > 0 ? uri.getPort() : ("wss".equalsIgnoreCase(uri.getScheme()) ? 443 : 7880);
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(host, port), 1500);
            }
            return new ServiceProbeDto("LIVEKIT", "UP", System.currentTimeMillis() - start, "SFU signaling endpoint reachable", Instant.now());
        } catch (Exception ex) {
            return new ServiceProbeDto("LIVEKIT", "DOWN", System.currentTimeMillis() - start, "LiveKit host unreachable", Instant.now());
        }
    }

    private ServiceProbeDto probeEmail() {
        if (!emailService.isConfigured()) {
            return new ServiceProbeDto("EMAIL_SMTP", "NOT_CONFIGURED", 0, "APP_MAIL_ENABLED=false", Instant.now());
        }
        long start = System.currentTimeMillis();
        boolean ok = emailService.probeSmtpConnectivity();
        return new ServiceProbeDto("EMAIL_SMTP", ok ? "UP" : "DOWN", System.currentTimeMillis() - start, "SMTP host: " + emailService.getHost(), Instant.now());
    }

    private ServiceProbeDto probeBillingGateway() {
        boolean configured = paymentGateway.isConfigured() && paymentGateway.isWebhookVerificationConfigured();
        return new ServiceProbeDto(
                "PAYMENT_GATEWAY",
                configured ? "UP" : "NOT_CONFIGURED",
                0,
                configured ? paymentGateway.getProviderName() + " keys & webhook verification configured" : "Set STRIPE_SECRET_KEY & STRIPE_WEBHOOK_SECRET for live payments",
                Instant.now()
        );
    }
}
