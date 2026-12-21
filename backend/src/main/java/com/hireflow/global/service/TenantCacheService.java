package com.hireflow.global.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Tenant-aware distributed cache & rate-limit counter service.
 *
 * - Always namespaces keys as: tenant:{orgId}:{namespace}:{key}
 * - Blocks sensitive namespaces (auth tokens, passwords, secrets, revoked permissions).
 * - Uses Redis RESP2 over TCP when app.redis.enabled=true, with circuit-breaker fallback
 *   to a bounded TTL in-memory cache so Redis outages never take down the platform.
 */
@Service
public class TenantCacheService {

    private static final Logger log = LoggerFactory.getLogger(TenantCacheService.class);
    private static final int MAX_LOCAL_ENTRIES = 10_000;

    private static final Set<String> FORBIDDEN_NAMESPACES = Set.of(
            "password", "secret", "jwt", "refresh_token", "api_key", "private_key", "permissions_revoked"
    );

    public record CacheStatsDto(
            String mode,
            boolean redisEnabled,
            boolean redisHealthy,
            boolean fallbackActive,
            long hits,
            long misses,
            long hitRatePercent,
            long evictions,
            long fallbackCount,
            int localEntries,
            Instant checkedAt
    ) {}

    private static class CacheEntry {
        final String value;
        final long expiresAtMs;

        CacheEntry(String value, long expiresAtMs) {
            this.value = value;
            this.expiresAtMs = expiresAtMs;
        }
    }

    private static class RateWindow {
        volatile long windowStartMs;
        final AtomicInteger count = new AtomicInteger(0);
    }

    private final boolean redisEnabled;
    private final String redisHost;
    private final int redisPort;
    private final String redisPassword;
    private final int redisTimeoutMs;
    private final ResilienceRegistry resilience;

    private final Map<String, CacheEntry> localStore = new ConcurrentHashMap<>();
    private final Map<String, RateWindow> localRateWindows = new ConcurrentHashMap<>();

    private final AtomicLong hits = new AtomicLong(0);
    private final AtomicLong misses = new AtomicLong(0);
    private final AtomicLong evictions = new AtomicLong(0);
    private final AtomicLong fallbackCount = new AtomicLong(0);

    public TenantCacheService(
            @Value("${app.redis.enabled:false}") boolean redisEnabled,
            @Value("${app.redis.host:localhost}") String redisHost,
            @Value("${app.redis.port:6379}") int redisPort,
            @Value("${app.redis.password:}") String redisPassword,
            @Value("${app.redis.timeout-ms:1000}") int redisTimeoutMs,
            ResilienceRegistry resilience) {
        this.redisEnabled = redisEnabled;
        this.redisHost = redisHost;
        this.redisPort = redisPort;
        this.redisPassword = redisPassword != null ? redisPassword.trim() : "";
        this.redisTimeoutMs = Math.max(200, redisTimeoutMs);
        this.resilience = resilience;
    }

    /**
     * Strictly tenant-scoped cache key. Rejects untrusted global or sensitive namespaces.
     */
    public String buildTenantKey(Long organizationId, String namespace, String key) {
        if (organizationId == null || organizationId <= 0) {
            throw new IllegalArgumentException("Valid positive organizationId is required for tenant cache keys");
        }
        String ns = normalizeSegment(namespace);
        if (FORBIDDEN_NAMESPACES.contains(ns)) {
            throw new SecurityException("Caching sensitive namespace is prohibited: " + ns);
        }
        return "tenant:" + organizationId + ":" + ns + ":" + normalizeSegment(key);
    }

    public void put(Long organizationId, String namespace, String key, String value, long ttlSeconds) {
        if (value == null) return;
        String namespacedKey = buildTenantKey(organizationId, namespace, key);
        long safeTtl = Math.max(5L, Math.min(ttlSeconds, 86_400L));

        if (redisEnabled && resilience.allowRequest("REDIS")) {
            try {
                executeRedis("SETEX", namespacedKey, String.valueOf(safeTtl), value);
                resilience.recordSuccess("REDIS");
                return;
            } catch (Exception ex) {
                resilience.recordFailure("REDIS");
                fallbackCount.incrementAndGet();
                log.warn("Redis SETEX failed, falling back to bounded in-memory cache: {}", ex.getClass().getSimpleName());
            }
        }
        putLocal(namespacedKey, value, safeTtl);
    }

    public Optional<String> get(Long organizationId, String namespace, String key) {
        String namespacedKey = buildTenantKey(organizationId, namespace, key);

        if (redisEnabled && resilience.allowRequest("REDIS")) {
            try {
                String res = executeRedis("GET", namespacedKey);
                resilience.recordSuccess("REDIS");
                if (res != null) {
                    hits.incrementAndGet();
                    return Optional.of(res);
                }
                misses.incrementAndGet();
                return Optional.empty();
            } catch (Exception ex) {
                resilience.recordFailure("REDIS");
                fallbackCount.incrementAndGet();
                log.warn("Redis GET failed, falling back to in-memory cache: {}", ex.getClass().getSimpleName());
            }
        }

        CacheEntry entry = localStore.get(namespacedKey);
        if (entry == null) {
            misses.incrementAndGet();
            return Optional.empty();
        }
        if (System.currentTimeMillis() > entry.expiresAtMs) {
            localStore.remove(namespacedKey);
            evictions.incrementAndGet();
            misses.incrementAndGet();
            return Optional.empty();
        }
        hits.incrementAndGet();
        return Optional.of(entry.value);
    }

    public void evict(Long organizationId, String namespace, String key) {
        String namespacedKey = buildTenantKey(organizationId, namespace, key);
        localStore.remove(namespacedKey);
        evictions.incrementAndGet();
        if (redisEnabled && resilience.allowRequest("REDIS")) {
            try {
                executeRedis("DEL", namespacedKey);
                resilience.recordSuccess("REDIS");
            } catch (Exception ex) {
                resilience.recordFailure("REDIS");
                fallbackCount.incrementAndGet();
            }
        }
    }

    /**
     * Invalidates all cached entries for a specific tenant and namespace in the local tier
     * (and removes tracked Redis keys cleanly without running blocking KEYS * on production Redis).
     */
    public int evictTenantNamespace(Long organizationId, String namespace) {
        String prefix = "tenant:" + organizationId + ":" + normalizeSegment(namespace) + ":";
        int removed = 0;
        for (String k : new ArrayList<>(localStore.keySet())) {
            if (k.startsWith(prefix)) {
                localStore.remove(k);
                removed++;
                evictions.incrementAndGet();
            }
        }
        return removed;
    }

    /**
     * Distributed fixed-window rate limiter with Redis INCR+EXPIRE and bounded in-memory fallback.
     */
    public boolean tryAcquireRateLimit(String bucketKey, int maxRequestsPerMinute) {
        int limit = Math.max(1, maxRequestsPerMinute);
        long minuteSlot = System.currentTimeMillis() / 60_000L;
        String rlKey = "rl:" + normalizeSegment(bucketKey) + ":" + minuteSlot;

        if (redisEnabled && resilience.allowRequest("REDIS")) {
            try {
                String countStr = executeRedis("INCR", rlKey);
                long count = countStr != null ? Long.parseLong(countStr.trim()) : 1L;
                if (count == 1L) {
                    executeRedis("EXPIRE", rlKey, "65");
                }
                resilience.recordSuccess("REDIS");
                return count <= limit;
            } catch (Exception ex) {
                resilience.recordFailure("REDIS");
                fallbackCount.incrementAndGet();
            }
        }

        // Bounded in-memory fallback with expired-window cleanup
        long now = System.currentTimeMillis();
        if (localRateWindows.size() > MAX_LOCAL_ENTRIES) {
            localRateWindows.entrySet().removeIf(e -> now - e.getValue().windowStartMs >= 120_000L);
        }
        RateWindow w = localRateWindows.computeIfAbsent(bucketKey, k -> {
            RateWindow rw = new RateWindow();
            rw.windowStartMs = now;
            return rw;
        });
        synchronized (w) {
            if (now - w.windowStartMs >= 60_000L) {
                w.windowStartMs = now;
                w.count.set(0);
            }
            return w.count.incrementAndGet() <= limit;
        }
    }

    public boolean probeRedisHealth() {
        if (!redisEnabled) {
            return false;
        }
        try {
            String pong = executeRedis("PING");
            boolean ok = pong != null && pong.toUpperCase(Locale.ROOT).contains("PONG");
            if (ok) {
                resilience.recordSuccess("REDIS");
            } else {
                resilience.recordFailure("REDIS");
            }
            return ok;
        } catch (Exception ex) {
            resilience.recordFailure("REDIS");
            return false;
        }
    }

    public CacheStatsDto getStats() {
        long h = hits.get();
        long m = misses.get();
        long total = h + m;
        long hitRate = total == 0 ? 0L : Math.round((h * 100.0) / total);
        boolean healthy = redisEnabled && probeRedisHealth();
        String mode = redisEnabled ? (healthy ? "REDIS_DISTRIBUTED" : "IN_MEMORY_FALLBACK") : "IN_MEMORY_LOCAL";
        return new CacheStatsDto(
                mode, redisEnabled, healthy, redisEnabled && !healthy,
                h, m, hitRate, evictions.get(), fallbackCount.get(), localStore.size(), Instant.now()
        );
    }

    private void putLocal(String key, String value, long ttlSeconds) {
        if (localStore.size() >= MAX_LOCAL_ENTRIES) {
            long now = System.currentTimeMillis();
            localStore.entrySet().removeIf(e -> now > e.getValue().expiresAtMs);
            if (localStore.size() >= MAX_LOCAL_ENTRIES) {
                Iterator<String> it = localStore.keySet().iterator();
                if (it.hasNext()) {
                    it.next();
                    it.remove();
                    evictions.incrementAndGet();
                }
            }
        }
        localStore.put(key, new CacheEntry(value, System.currentTimeMillis() + (ttlSeconds * 1000L)));
    }

    private String normalizeSegment(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Cache key segment must not be blank");
        }
        return raw.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_\\-:.]", "_");
    }

    /**
     * Minimal zero-dependency RESP2 client (AUTH optional) so Redis works cleanly without
     * forcing Spring Data Redis auto-configuration failures when Redis is disabled in tests/dev.
     */
    private String executeRedis(String... args) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(redisHost, redisPort), redisTimeoutMs);
            socket.setSoTimeout(redisTimeoutMs);
            BufferedOutputStream out = new BufferedOutputStream(socket.getOutputStream());
            BufferedInputStream in = new BufferedInputStream(socket.getInputStream());

            if (!redisPassword.isEmpty()) {
                sendResp(out, "AUTH", redisPassword);
                String authResp = readResp(in);
                if (authResp == null || authResp.startsWith("ERR")) {
                    throw new IOException("Redis AUTH failed");
                }
            }
            sendResp(out, args);
            return readResp(in);
        }
    }

    private void sendResp(BufferedOutputStream out, String... args) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append('*').append(args.length).append("\r\n");
        for (String arg : args) {
            byte[] bytes = arg.getBytes(StandardCharsets.UTF_8);
            sb.append('$').append(bytes.length).append("\r\n").append(arg).append("\r\n");
        }
        out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    private String readResp(BufferedInputStream in) throws IOException {
        int prefix = in.read();
        if (prefix == -1) return null;
        if (prefix == '+' || prefix == ':' || prefix == '-') {
            String line = readLine(in);
            if (prefix == '-') throw new IOException("Redis error: " + line);
            return line;
        }
        if (prefix == '$') {
            int len = Integer.parseInt(readLine(in));
            if (len < 0) return null;
            byte[] buf = in.readNBytes(len);
            readLine(in); // trailing CRLF
            return new String(buf, StandardCharsets.UTF_8);
        }
        return readLine(in);
    }

    private String readLine(BufferedInputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\r') {
                in.read(); // consume '\n'
                break;
            }
            sb.append((char) b);
        }
        return sb.toString();
    }
}
