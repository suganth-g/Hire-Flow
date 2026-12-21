package com.hireflow.platform.service;

import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.time.Instant;

/**
 * Thread-safe live request metrics accumulator fed exclusively by real HTTP traffic.
 */
@Component
public class PlatformMetricsRegistry {

    public record ErrorTraceDto(String correlationId, String method, String path, int status, Instant timestamp) {}

    private static final int MAX_SAMPLES = 500;
    private static final int MAX_ERRORS = 25;

    private final AtomicLong totalRequests = new AtomicLong(0);
    private final AtomicLong clientErrors = new AtomicLong(0);
    private final AtomicLong serverErrors = new AtomicLong(0);
    private final Deque<Long> latenciesMs = new ArrayDeque<>(MAX_SAMPLES);
    private final Deque<ErrorTraceDto> recentErrors = new ArrayDeque<>(MAX_ERRORS);

    public void recordRequest(String correlationId, String method, String path, int status, long durationMs) {
        totalRequests.incrementAndGet();
        if (status >= 400 && status < 500) {
            clientErrors.incrementAndGet();
        } else if (status >= 500) {
            serverErrors.incrementAndGet();
            synchronized (recentErrors) {
                if (recentErrors.size() >= MAX_ERRORS) {
                    recentErrors.removeFirst();
                }
                recentErrors.addLast(new ErrorTraceDto(correlationId, method, path, status, Instant.now()));
            }
        }
        synchronized (latenciesMs) {
            if (latenciesMs.size() >= MAX_SAMPLES) {
                latenciesMs.removeFirst();
            }
            latenciesMs.addLast(durationMs);
        }
    }

    public long getTotalRequests() {
        return totalRequests.get();
    }

    public long getClientErrors() {
        return clientErrors.get();
    }

    public long getServerErrors() {
        return serverErrors.get();
    }

    public double getErrorRatePercent() {
        long total = totalRequests.get();
        if (total == 0) return 0.0;
        return Math.round(((double) serverErrors.get() / total) * 10000.0) / 100.0;
    }

    public double getAverageLatencyMs() {
        long[] copy;
        synchronized (latenciesMs) {
            if (latenciesMs.isEmpty()) return 0.0;
            copy = latenciesMs.stream().mapToLong(Long::longValue).toArray();
        }
        double sum = 0;
        for (long v : copy) sum += v;
        return Math.round((sum / copy.length) * 100.0) / 100.0;
    }

    public long getP95LatencyMs() {
        return getPercentileLatencyMs(0.95);
    }

    public long getP99LatencyMs() {
        return getPercentileLatencyMs(0.99);
    }

    private long getPercentileLatencyMs(double percentile) {
        long[] copy;
        synchronized (latenciesMs) {
            if (latenciesMs.isEmpty()) return 0L;
            copy = latenciesMs.stream().mapToLong(Long::longValue).toArray();
        }
        Arrays.sort(copy);
        int idx = Math.min(copy.length - 1, (int) Math.ceil(copy.length * percentile) - 1);
        return copy[Math.max(0, idx)];
    }

    public List<ErrorTraceDto> getRecentErrors() {
        synchronized (recentErrors) {
            return new ArrayList<>(recentErrors);
        }
    }
}
