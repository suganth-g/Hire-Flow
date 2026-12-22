package com.hireflow.ecosystem.service;

import com.hireflow.ecosystem.entity.ApiKeyCredential;
import com.hireflow.ecosystem.entity.ApiUsageRecord;
import com.hireflow.ecosystem.entity.OAuthTokenRecord;
import com.hireflow.ecosystem.repository.ApiKeyCredentialRepository;
import com.hireflow.ecosystem.repository.ApiUsageRecordRepository;
import com.hireflow.ecosystem.repository.OAuthTokenRecordRepository;
import com.hireflow.global.service.TenantCacheService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

/**
 * Authenticates Public REST API v2 requests using scoped X-API-Key OR OAuth 2.0 Bearer tokens,
 * enforces per-credential rate limits, sets API version headers, and logs usage to api_usage_records.
 * Registered exclusively inside Spring Security's FilterChainProxy via FilterRegistrationBean(enabled=false).
 */
@Component
public class PublicApiAuthFilter extends OncePerRequestFilter {

    public static final String ATTR_PUBLIC_PRINCIPAL = "HIREFLOW_PUBLIC_API_PRINCIPAL";

    public record PublicApiPrincipal(
            Long organizationId,
            Long apiKeyId,
            String oauthClientId,
            Long developerAppId,
            Set<String> scopes,
            String authMode
    ) {
        public boolean hasScope(String requiredScope) {
            return scopes.contains(requiredScope);
        }
    }

    private final ApiKeyCredentialRepository apiKeyRepo;
    private final OAuthTokenRecordRepository oauthTokenRepo;
    private final ApiUsageRecordRepository usageRepo;
    private final EcosystemSecurityService security;
    private final TenantCacheService cacheService;
    private final SecretKey jwtSigningKey;

    public PublicApiAuthFilter(
            ApiKeyCredentialRepository apiKeyRepo,
            OAuthTokenRecordRepository oauthTokenRepo,
            ApiUsageRecordRepository usageRepo,
            EcosystemSecurityService security,
            TenantCacheService cacheService,
            @Value("${app.jwt.secret}") String jwtSecret) {
        this.apiKeyRepo = apiKeyRepo;
        this.oauthTokenRepo = oauthTokenRepo;
        this.usageRepo = usageRepo;
        this.security = security;
        this.cacheService = cacheService;
        this.jwtSigningKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        String path = request.getRequestURI();
        if (path == null) return true;
        boolean isPublicApi = path.startsWith("/api/public/v2") || path.startsWith("/api/v2/public");
        if (!isPublicApi) return true;
        return path.startsWith("/api/public/v2/meta") || path.startsWith("/api/v2/public/meta");
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain)
            throws ServletException, IOException {

        long start = System.currentTimeMillis();
        response.setHeader("X-API-Version", "2026-12");

        PublicApiPrincipal principal = null;
        String errorCode = null;
        int limitPerMin = 120;

        try {
            String apiKeyHeader = request.getHeader("X-API-Key");
            String authHeader = request.getHeader("Authorization");

            if (apiKeyHeader != null && !apiKeyHeader.isBlank()) {
                String hash = security.sha256Hex(apiKeyHeader.trim());
                Optional<ApiKeyCredential> opt = apiKeyRepo.findByKeyHashAndRevokedFalse(hash);
                if (opt.isEmpty()) {
                    errorCode = "INVALID_API_KEY";
                    writeJsonError(response, 401, errorCode, "Invalid or revoked API key");
                    return;
                }
                ApiKeyCredential cred = opt.get();
                if (cred.getExpiresAt() != null && cred.getExpiresAt().isBefore(Instant.now())) {
                    errorCode = "EXPIRED_API_KEY";
                    writeJsonError(response, 401, errorCode, "API key has expired");
                    return;
                }
                limitPerMin = cred.getRateLimitPerMinute();
                cred.setLastUsedAt(Instant.now());
                apiKeyRepo.save(cred);
                Set<String> scopes = parseScopes(cred.getScopes());
                principal = new PublicApiPrincipal(cred.getOrganizationId(), cred.getId(), null, cred.getDeveloperAppId(), scopes, "API_KEY");
            } else if (authHeader != null && authHeader.startsWith("Bearer ")) {
                String token = authHeader.substring(7).trim();
                Optional<OAuthTokenRecord> optToken = validateOAuthAccessToken(token);
                if (optToken.isEmpty()) {
                    errorCode = "INVALID_OAUTH_TOKEN";
                    writeJsonError(response, 401, errorCode, "Invalid, expired, or revoked OAuth 2.0 access token");
                    return;
                }
                OAuthTokenRecord rec = optToken.get();
                Set<String> scopes = parseScopes(rec.getScopes());
                principal = new PublicApiPrincipal(rec.getOrganizationId(), null, rec.getClientId(), null, scopes, "OAUTH2");
            } else {
                errorCode = "MISSING_CREDENTIALS";
                writeJsonError(response, 401, errorCode, "Provide X-API-Key or OAuth 2.0 Bearer access token");
                return;
            }

            String bucket = "pubapi:" + principal.organizationId() + ":"
                    + (principal.apiKeyId() != null ? "k" + principal.apiKeyId() : "c" + principal.oauthClientId());
            response.setHeader("X-RateLimit-Limit", String.valueOf(limitPerMin));
            if (!cacheService.tryAcquireRateLimit(bucket, limitPerMin)) {
                errorCode = "RATE_LIMIT_EXCEEDED";
                response.setHeader("Retry-After", "60");
                writeJsonError(response, 429, errorCode, "Public API rate limit exceeded");
                return;
            }

            request.setAttribute(ATTR_PUBLIC_PRINCIPAL, principal);
            var authorities = principal.scopes().stream()
                    .map(s -> new SimpleGrantedAuthority("SCOPE_" + s))
                    .toList();
            var auth = new UsernamePasswordAuthenticationToken("public-api:" + principal.organizationId(), null, authorities);
            SecurityContextHolder.getContext().setAuthentication(auth);

            filterChain.doFilter(request, response);
        } finally {
            long latencyMs = Math.max(1L, System.currentTimeMillis() - start);
            recordUsage(principal, request, response.getStatus(), latencyMs, errorCode);
        }
    }

    private Optional<OAuthTokenRecord> validateOAuthAccessToken(String bearerJwt) {
        try {
            Claims claims = Jwts.parser().verifyWith(jwtSigningKey).build().parseSignedClaims(bearerJwt).getPayload();
            if (!"oauth_access".equals(claims.get("token_type"))) {
                return Optional.empty();
            }
            String jti = claims.getId();
            if (jti == null) return Optional.empty();
            return oauthTokenRepo.findByAccessTokenJti(jti)
                    .filter(rec -> !rec.isRevoked() && rec.getExpiresAt().isAfter(Instant.now()));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private Set<String> parseScopes(String csv) {
        Set<String> out = new LinkedHashSet<>();
        if (csv != null) {
            for (String s : csv.split(",")) {
                String t = s.trim();
                if (!t.isEmpty()) out.add(t);
            }
        }
        return out;
    }

    private void writeJsonError(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().write("{\"success\":false,\"errorCode\":\"" + code + "\",\"message\":\"" + message + "\"}");
    }

    private void recordUsage(PublicApiPrincipal p, HttpServletRequest req, int status, long latencyMs, String errCode) {
        try {
            ApiUsageRecord rec = new ApiUsageRecord();
            rec.setOrganizationId(p != null ? p.organizationId() : null);
            rec.setApiKeyId(p != null ? p.apiKeyId() : null);
            rec.setOauthClientId(p != null ? p.oauthClientId() : null);
            rec.setDeveloperAppId(p != null ? p.developerAppId() : null);
            rec.setApiVersion("v2");
            rec.setHttpMethod(req.getMethod());
            rec.setEndpointPath(req.getRequestURI());
            rec.setStatusCode(status);
            rec.setLatencyMs(latencyMs);
            rec.setCorrelationId(MDC.get("correlationId"));
            rec.setScopesUsed(p != null ? String.join(",", p.scopes()) : null);
            rec.setErrorCode(errCode != null ? errCode : (status >= 400 ? "HTTP_" + status : null));
            usageRepo.save(rec);
        } catch (Exception ignored) {
            // Usage telemetry must never break API response
        }
    }
}
