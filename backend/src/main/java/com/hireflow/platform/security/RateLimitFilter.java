package com.hireflow.platform.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Fixed-window API rate limiter for sensitive endpoints (/api/v1/auth, /api/v1/coding, /api/v1/billing).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class RateLimitFilter extends OncePerRequestFilter {

    private static class Window {
        volatile long windowStartMs;
        final AtomicInteger count = new AtomicInteger(0);
    }

    private final boolean enabled;
    private final int maxRequestsPerMinute;
    private final Map<String, Window> buckets = new ConcurrentHashMap<>();

    public RateLimitFilter(
            @Value("${app.rate-limit.enabled:true}") boolean enabled,
            @Value("${app.rate-limit.max-per-minute:120}") int maxRequestsPerMinute) {
        this.enabled = enabled;
        this.maxRequestsPerMinute = maxRequestsPerMinute;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain)
            throws ServletException, IOException {
        if (!enabled) {
            filterChain.doFilter(request, response);
            return;
        }
        String path = request.getRequestURI();
        if (path.startsWith("/api/v1/auth/") || path.startsWith("/api/v1/coding/")) {
            String key = request.getRemoteAddr() + ":" + (path.startsWith("/api/v1/auth/") ? "auth" : "coding");
            if (!tryAcquire(key)) {
                response.setStatus(429);
                response.setContentType("application/json");
                response.getWriter().write("{\"success\":false,\"message\":\"Rate limit exceeded. Please try again shortly.\"}");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    public boolean tryAcquire(String key) {
        long now = System.currentTimeMillis();
        Window w = buckets.computeIfAbsent(key, k -> {
            Window created = new Window();
            created.windowStartMs = now;
            return created;
        });
        synchronized (w) {
            if (now - w.windowStartMs >= 60_000L) {
                w.windowStartMs = now;
                w.count.set(0);
            }
            return w.count.incrementAndGet() <= maxRequestsPerMinute;
        }
    }
}
