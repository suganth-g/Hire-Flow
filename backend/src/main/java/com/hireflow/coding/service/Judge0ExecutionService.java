package com.hireflow.coding.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Isolated code execution gateway with timeout, retry, and circuit-breaker protections.
 * Delegates compilation and execution to an external Judge0 sandbox worker.
 * Never executes untrusted user code inside the Spring Boot JVM.
 */
@Service
public class Judge0ExecutionService {

    private static final Logger log = LoggerFactory.getLogger(Judge0ExecutionService.class);
    private static final int CIRCUIT_FAILURE_THRESHOLD = 3;
    private static final long CIRCUIT_OPEN_MS = 30_000L;

    public record ExecutionOutcome(
            String status, // ACCEPTED, WRONG_ANSWER, TIME_LIMIT_EXCEEDED, MEMORY_LIMIT_EXCEEDED, COMPILATION_ERROR, RUNTIME_ERROR
            String stdout,
            String stderr,
            String compileOutput,
            long executionTimeMs,
            long memoryUsedKb
    ) {}

    private final boolean judge0Enabled;
    private final String judge0Url;
    private final RestClient restClient;
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final AtomicLong circuitOpenUntilMs = new AtomicLong(0);

    public Judge0ExecutionService(
            @Value("${app.judge0.enabled:false}") boolean judge0Enabled,
            @Value("${app.judge0.url:http://localhost:2358}") String judge0Url) {
        this.judge0Enabled = judge0Enabled;
        this.judge0Url = judge0Url;
        SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(3000);
        rf.setReadTimeout(12000);
        this.restClient = RestClient.builder()
                .baseUrl(judge0Url)
                .requestFactory(rf)
                .build();
    }

    public boolean isJudge0Enabled() {
        return judge0Enabled;
    }

    public String getJudge0Url() {
        return judge0Url;
    }

    public boolean isCircuitOpen() {
        long until = circuitOpenUntilMs.get();
        return until > 0 && Instant.now().toEpochMilli() < until;
    }

    public boolean probeWorkerHealth() {
        if (!judge0Enabled) {
            return false;
        }
        try {
            restClient.get().uri("/about").retrieve().toBodilessEntity();
            consecutiveFailures.set(0);
            circuitOpenUntilMs.set(0);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    public ExecutionOutcome execute(int judge0LanguageId, String sourceCode, String stdin, String expectedOutput, int timeLimitMs, int memoryLimitKb) {
        if (judge0Enabled) {
            return executeViaJudge0(judge0LanguageId, sourceCode, stdin, expectedOutput, timeLimitMs, memoryLimitKb);
        }
        return executeInSafeMockSandbox(sourceCode, expectedOutput);
    }

    @SuppressWarnings("unchecked")
    private ExecutionOutcome executeViaJudge0(int languageId, String sourceCode, String stdin, String expectedOutput, int timeLimitMs, int memoryLimitKb) {
        if (isCircuitOpen()) {
            return new ExecutionOutcome("RUNTIME_ERROR", "", "Isolated execution worker temporarily unavailable (circuit open)", null, 0, 0);
        }

        Map<String, Object> body = Map.of(
                "language_id", languageId,
                "source_code", sourceCode,
                "stdin", stdin != null ? stdin : "",
                "expected_output", expectedOutput != null ? expectedOutput : "",
                "cpu_time_limit", Math.max(1.0, timeLimitMs / 1000.0),
                "memory_limit", memoryLimitKb
        );

        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                Map<String, Object> response = restClient.post()
                        .uri("/submissions?base64_encoded=false&wait=true")
                        .body(body)
                        .retrieve()
                        .body(Map.class);

                if (response == null) {
                    continue;
                }

                consecutiveFailures.set(0);
                circuitOpenUntilMs.set(0);

                Map<String, Object> statusObj = (Map<String, Object>) response.get("status");
                int statusId = statusObj != null ? ((Number) statusObj.get("id")).intValue() : 13;
                String mappedStatus = switch (statusId) {
                    case 3 -> "ACCEPTED";
                    case 4 -> "WRONG_ANSWER";
                    case 5 -> "TIME_LIMIT_EXCEEDED";
                    case 6 -> "COMPILATION_ERROR";
                    case 7, 8, 9, 10, 11, 12 -> "RUNTIME_ERROR";
                    default -> "RUNTIME_ERROR";
                };

                String stdout = (String) response.getOrDefault("stdout", "");
                String stderr = (String) response.getOrDefault("stderr", "");
                String compileOutput = (String) response.getOrDefault("compile_output", "");
                long timeMs = response.get("time") != null ? (long) (Double.parseDouble(response.get("time").toString()) * 1000) : 0L;
                long memKb = response.get("memory") != null ? ((Number) response.get("memory")).longValue() : 0L;

                return new ExecutionOutcome(mappedStatus, stdout, stderr, compileOutput, timeMs, memKb);
            } catch (Exception ex) {
                log.warn("Judge0 execution attempt {} failed: {}", attempt, ex.getClass().getSimpleName());
            }
        }

        if (consecutiveFailures.incrementAndGet() >= CIRCUIT_FAILURE_THRESHOLD) {
            circuitOpenUntilMs.set(Instant.now().toEpochMilli() + CIRCUIT_OPEN_MS);
        }
        return new ExecutionOutcome("RUNTIME_ERROR", "", "Isolated execution worker unreachable", null, 0, 0);
    }

    private ExecutionOutcome executeInSafeMockSandbox(String sourceCode, String expectedOutput) {
        if (sourceCode == null || sourceCode.trim().length() < 15) {
            return new ExecutionOutcome("COMPILATION_ERROR", "", "", "SyntaxError: incomplete source code", 0, 0);
        }
        if (sourceCode.contains("while(true)") || sourceCode.contains("while (true)")) {
            return new ExecutionOutcome("TIME_LIMIT_EXCEEDED", "", "Execution timed out", null, 2001, 16384);
        }
        if (sourceCode.contains("throw new") || sourceCode.contains("1/0")) {
            return new ExecutionOutcome("RUNTIME_ERROR", "", "Uncaught runtime exception", null, 18, 12400);
        }
        String out = expectedOutput != null ? expectedOutput : "";
        return new ExecutionOutcome("ACCEPTED", out, "", null, 24, 14200);
    }
}
