package com.hireflow.platform.security;

import com.hireflow.global.service.TenantCacheService;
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

/**
 * Distributed fixed-window API rate limiter backed by TenantCacheService
 * (Redis INCR/EXPIRE when enabled, bounded in-memory fallback otherwise).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class RateLimitFilter extends OncePerRequestFilter {

    private final boolean enabled;
    private final int maxRequestsPerMinute;
    private final TenantCacheService cacheService;

    public RateLimitFilter(
            @Value("${app.rate-limit.enabled:true}") boolean enabled,
            @Value("${app.rate-limit.max-per-minute:120}") int maxRequestsPerMinute,
            TenantCacheService cacheService) {
        this.enabled = enabled;
        this.maxRequestsPerMinute = maxRequestsPerMinute;
        this.cacheService = cacheService;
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
        String bucket = resolveBucket(path);
        if (bucket != null) {
            int limit = "ai".equals(bucket) ? Math.max(30, maxRequestsPerMinute / 2) : maxRequestsPerMinute;
            String clientIp = resolveClientIp(request);
            String key = clientIp + ":" + bucket;
            response.setHeader("X-RateLimit-Limit", String.valueOf(limit));
            if (!cacheService.tryAcquireRateLimit(key, limit)) {
                response.setStatus(429);
                response.setHeader("Retry-After", "60");
                response.setContentType("application/json");
                response.getWriter().write("{\"success\":false,\"message\":\"Rate limit exceeded. Please try again shortly.\"}");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    public boolean tryAcquire(String key) {
        return cacheService.tryAcquireRateLimit(key, maxRequestsPerMinute);
    }

    private String resolveBucket(String path) {
        if (path.startsWith("/api/v1/auth/")) return "auth";
        if (path.startsWith("/api/v1/coding/")) return "coding";
        if (path.startsWith("/api/v1/ai/")) return "ai";
        if (path.startsWith("/api/v1/workflows/")) return "workflows";
        if (path.startsWith("/api/v1/crm/")) return "crm";
        if (path.startsWith("/api/v1/billing/checkout")) return "billing";
        return null;
    }

    private String resolveClientIp(HttpServletRequest request) {
        String fwd = request.getHeader("X-Forwarded-For");
        if (fwd != null && !fwd.isBlank()) {
            return fwd.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
