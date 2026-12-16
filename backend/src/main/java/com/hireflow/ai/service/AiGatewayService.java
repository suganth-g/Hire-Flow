package com.hireflow.ai.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Provider-independent LLM gateway with timeouts, retries, circuit breaker, and usage tracking.
 * All AI responses are strictly decision-support outputs requiring human oversight.
 */
@Service
public class AiGatewayService {

    private static final Logger log = LoggerFactory.getLogger(AiGatewayService.class);
    private static final int CIRCUIT_FAILURE_THRESHOLD = 3;
    private static final long CIRCUIT_OPEN_MS = 30_000L;

    private final String apiKey;
    private final String model;
    private final RestClient restClient;
    private final JdbcTemplate jdbcTemplate;
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final AtomicLong circuitOpenUntilMs = new AtomicLong(0);

    public AiGatewayService(
            @Value("${AI_API_KEY:}") String apiKey,
            @Value("${app.ai.model:gpt-4o-mini}") String model,
            @Value("${app.ai.endpoint:https://api.openai.com/v1/chat/completions}") String endpoint,
            @Value("${app.ai.timeout-ms:10000}") int timeoutMs,
            JdbcTemplate jdbcTemplate) {
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.model = model;
        this.jdbcTemplate = jdbcTemplate;
        SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(Math.min(5000, timeoutMs));
        rf.setReadTimeout(timeoutMs);
        this.restClient = RestClient.builder()
                .baseUrl(endpoint)
                .requestFactory(rf)
                .build();
    }

    public boolean isConfigured() {
        return !apiKey.isBlank();
    }

    public boolean isCircuitOpen() {
        long until = circuitOpenUntilMs.get();
        return until > 0 && Instant.now().toEpochMilli() < until;
    }

    public int getConsecutiveFailures() {
        return consecutiveFailures.get();
    }

    public String getModel() {
        return model;
    }

    public String complete(String systemPrompt, String userPrompt, String fallbackResponse) {
        return completeWithFeature("GENERAL_COMPLETION", systemPrompt, userPrompt, fallbackResponse);
    }

    @SuppressWarnings("unchecked")
    public String completeWithFeature(String featureName, String systemPrompt, String userPrompt, String fallbackResponse) {
        if (!isConfigured()) {
            logUsage("FALLBACK_LOCAL", featureName, 0, true);
            return fallbackResponse;
        }
        if (isCircuitOpen()) {
            log.warn("AI provider circuit breaker is OPEN for feature {}", featureName);
            logUsage("OPENAI_COMPATIBLE", featureName, 0, false);
            return fallbackResponse;
        }

        int maxAttempts = 2;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                Map<String, Object> body = Map.of(
                        "model", model,
                        "messages", List.of(
                                Map.of("role", "system", "content", systemPrompt),
                                Map.of("role", "user", "content", userPrompt)
                        ),
                        "temperature", 0.3
                );
                Map<String, Object> response = restClient.post()
                        .header("Authorization", "Bearer " + apiKey)
                        .body(body)
                        .retrieve()
                        .body(Map.class);
                if (response != null && response.get("choices") instanceof List<?> choices && !choices.isEmpty()) {
                    Map<String, Object> first = (Map<String, Object>) choices.get(0);
                    Map<String, Object> msg = (Map<String, Object>) first.get("message");
                    if (msg != null && msg.get("content") != null) {
                        consecutiveFailures.set(0);
                        circuitOpenUntilMs.set(0);
                        int tokens = extractTokens(response);
                        logUsage("OPENAI_COMPATIBLE", featureName, tokens, true);
                        return msg.get("content").toString();
                    }
                }
            } catch (Exception ex) {
                log.warn("AI completion attempt {}/{} failed for {}: {}", attempt, maxAttempts, featureName, ex.getClass().getSimpleName());
                if (attempt < maxAttempts) {
                    try {
                        Thread.sleep(150L * attempt);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }

        int fails = consecutiveFailures.incrementAndGet();
        if (fails >= CIRCUIT_FAILURE_THRESHOLD) {
            circuitOpenUntilMs.set(Instant.now().toEpochMilli() + CIRCUIT_OPEN_MS);
        }
        logUsage("OPENAI_COMPATIBLE", featureName, 0, false);
        return fallbackResponse;
    }

    private int extractTokens(Map<String, Object> response) {
        Object usage = response.get("usage");
        if (usage instanceof Map<?, ?> map && map.get("total_tokens") instanceof Number n) {
            return n.intValue();
        }
        return 120;
    }

    private void logUsage(String providerName, String featureName, int tokens, boolean success) {
        try {
            jdbcTemplate.update(
                    "INSERT INTO ai_usage_logs (provider_name, feature_name, tokens_used, success) VALUES (?, ?, ?, ?)",
                    providerName, featureName, tokens, success
            );
        } catch (Exception ignored) {
            // Do not fail application requests if telemetry logging fails
        }
    }
}
