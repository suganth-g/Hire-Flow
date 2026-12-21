package com.hireflow.global.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Unified circuit breaker, bounded retry (exponential backoff + jitter), and
 * failure-isolation registry covering HireFlow's external and internal dependencies.
 */
@Service
public class ResilienceRegistry {

    private static final Logger log = LoggerFactory.getLogger(ResilienceRegistry.class);

    public static final List<String> TRACKED_DEPENDENCIES = List.of(
            "POSTGRESQL", "REDIS", "EMAIL_SMTP", "AI_PROVIDER",
            "JUDGE0", "LIVEKIT", "OBJECT_STORAGE", "BACKGROUND_WORKER"
    );

    public record BreakerSnapshotDto(
            String dependency,
            String state,
            int failureThreshold,
            int consecutiveFailures,
            long totalCalls,
            long totalFailures,
            long openUntilEpochMs,
            Instant lastFailureAt
    ) {}

    private static class BreakerState {
        final String dependency;
        final int failureThreshold;
        final long openDurationMs;
        final AtomicInteger consecutiveFailures = new AtomicInteger(0);
        final AtomicLong totalCalls = new AtomicLong(0);
        final AtomicLong totalFailures = new AtomicLong(0);
        final AtomicLong openUntilMs = new AtomicLong(0);
        volatile Instant lastFailureAt;

        BreakerState(String dependency, int failureThreshold, long openDurationMs) {
            this.dependency = dependency;
            this.failureThreshold = failureThreshold;
            this.openDurationMs = openDurationMs;
        }
    }

    private final Map<String, BreakerState> breakers = new ConcurrentHashMap<>();

    public ResilienceRegistry() {
        for (String dep : TRACKED_DEPENDENCIES) {
            int threshold = "POSTGRESQL".equals(dep) ? 5 : 3;
            long cooldown = "POSTGRESQL".equals(dep) ? 10_000L : 30_000L;
            breakers.put(dep, new BreakerState(dep, threshold, cooldown));
        }
    }

    public boolean allowRequest(String dependency) {
        BreakerState b = getOrCreate(dependency);
        long openUntil = b.openUntilMs.get();
        if (openUntil == 0) {
            return true;
        }
        if (System.currentTimeMillis() >= openUntil) {
            // HALF_OPEN probe allowed
            return true;
        }
        return false;
    }

    public void recordSuccess(String dependency) {
        BreakerState b = getOrCreate(dependency);
        b.totalCalls.incrementAndGet();
        b.consecutiveFailures.set(0);
        b.openUntilMs.set(0);
    }

    public void recordFailure(String dependency) {
        BreakerState b = getOrCreate(dependency);
        b.totalCalls.incrementAndGet();
        b.totalFailures.incrementAndGet();
        b.lastFailureAt = Instant.now();
        int fails = b.consecutiveFailures.incrementAndGet();
        if (fails >= b.failureThreshold) {
            long until = System.currentTimeMillis() + b.openDurationMs;
            b.openUntilMs.set(until);
            log.warn("Circuit breaker OPEN for {} after {} consecutive failures (cooldown={}ms)",
                    dependency, fails, b.openDurationMs);
        }
    }

    public void reset(String dependency) {
        BreakerState b = getOrCreate(dependency);
        b.consecutiveFailures.set(0);
        b.openUntilMs.set(0);
    }

    /**
     * Executes an operation protected by circuit breaker + bounded exponential backoff with jitter.
     * Avoids retry storms by capping attempts and honoring open-circuit fast-fail.
     */
    public <T> T executeWithResilience(
            String dependency,
            int maxAttempts,
            long baseBackoffMs,
            Callable<T> action,
            T fallbackValue) {
        if (!allowRequest(dependency)) {
            return fallbackValue;
        }
        int safeAttempts = Math.max(1, Math.min(maxAttempts, 5));
        for (int attempt = 1; attempt <= safeAttempts; attempt++) {
            try {
                T result = action.call();
                recordSuccess(dependency);
                return result;
            } catch (Exception ex) {
                log.warn("Resilient call to {} failed on attempt {}/{}: {}",
                        dependency, attempt, safeAttempts, ex.getClass().getSimpleName());
                if (attempt < safeAttempts && baseBackoffMs > 0) {
                    long backoff = baseBackoffMs * (1L << (attempt - 1));
                    long jitter = ThreadLocalRandom.current().nextLong(0, Math.max(1L, baseBackoffMs / 2));
                    try {
                        Thread.sleep(Math.min(backoff + jitter, 2000L));
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
        recordFailure(dependency);
        return fallbackValue;
    }

    public BreakerSnapshotDto getSnapshot(String dependency) {
        BreakerState b = getOrCreate(dependency);
        long openUntil = b.openUntilMs.get();
        String liveState = openUntil > System.currentTimeMillis() ? "OPEN"
                : (openUntil > 0 ? "HALF_OPEN" : "CLOSED");
        return new BreakerSnapshotDto(
                b.dependency, liveState, b.failureThreshold,
                b.consecutiveFailures.get(), b.totalCalls.get(),
                b.totalFailures.get(), openUntil, b.lastFailureAt
        );
    }

    public List<BreakerSnapshotDto> listAllSnapshots() {
        return TRACKED_DEPENDENCIES.stream().map(this::getSnapshot).toList();
    }

    private BreakerState getOrCreate(String dependency) {
        return breakers.computeIfAbsent(dependency, d -> new BreakerState(d, 3, 30_000L));
    }
}
