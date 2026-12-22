package com.hireflow.ecosystem.service;

import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.ecosystem.entity.*;
import com.hireflow.ecosystem.repository.*;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.service.TenantAccessService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

/**
 * Developer Portal, Scoped API Keys, OAuth 2.0 Authorization Code + PKCE,
 * Consent, Refresh Token Rotation with Reuse Detection, and API Usage Analytics.
 */
@Service
public class DeveloperAndOAuthService {

    public static final Set<String> SUPPORTED_SCOPES = Set.of(
            "jobs:read", "jobs:write",
            "candidates:read", "candidates:write",
            "applications:read",
            "interviews:read", "interviews:write",
            "assessments:read",
            "reports:read",
            "workflows:read", "notifications:read"
    );

    private static final Set<String> ORG_ADMIN_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "ADMIN");

    public record ApiKeyCreatedDto(
            Long id, Long organizationId, Long developerAppId, String name,
            String keyPrefix, String plaintextKeyOnce, String scopes, int rateLimitPerMinute,
            Instant expiresAt, Instant createdAt
    ) {}

    public record ApiKeyViewDto(
            Long id, Long organizationId, Long developerAppId, String name,
            String keyPrefix, String scopes, boolean revoked, int rateLimitPerMinute,
            Instant lastUsedAt, Instant expiresAt, Instant createdAt
    ) {}

    public record OAuthClientCreatedDto(
            Long id, Long developerAppId, Long organizationId, String clientId,
            String clientSecretPrefix, String plaintextSecretOnce, String clientName,
            List<String> redirectUris, List<String> allowedScopes, boolean pkceRequired, String status
    ) {}

    public record OAuthClientViewDto(
            Long id, Long developerAppId, Long organizationId, String clientId,
            String clientSecretPrefix, String clientName, List<String> redirectUris,
            List<String> allowedScopes, boolean pkceRequired, String status, Instant createdAt
    ) {}

    public record AuthorizeResponseDto(
            String authorizationCode, String redirectUri, String state,
            List<String> grantedScopes, Instant expiresAt
    ) {}

    public record OAuthTokenResponseDto(
            String accessToken, String refreshToken, String tokenType,
            long expiresInSeconds, String scope, Long organizationId, String clientId
    ) {}

    private final DeveloperAccountRepository devAccountRepo;
    private final DeveloperApplicationRepository devAppRepo;
    private final ApiKeyCredentialRepository apiKeyRepo;
    private final OAuthClientRepository oauthClientRepo;
    private final OAuthAuthorizationCodeRepository authCodeRepo;
    private final OAuthConsentRepository consentRepo;
    private final OAuthTokenRecordRepository tokenRepo;
    private final ApiUsageRecordRepository usageRepo;
    private final TenantAccessService tenantAccess;
    private final EcosystemSecurityService security;
    private final SecretKey jwtSigningKey;

    public DeveloperAndOAuthService(
            DeveloperAccountRepository devAccountRepo,
            DeveloperApplicationRepository devAppRepo,
            ApiKeyCredentialRepository apiKeyRepo,
            OAuthClientRepository oauthClientRepo,
            OAuthAuthorizationCodeRepository authCodeRepo,
            OAuthConsentRepository consentRepo,
            OAuthTokenRecordRepository tokenRepo,
            ApiUsageRecordRepository usageRepo,
            TenantAccessService tenantAccess,
            EcosystemSecurityService security,
            @Value("${app.jwt.secret}") String jwtSecret) {
        this.devAccountRepo = devAccountRepo;
        this.devAppRepo = devAppRepo;
        this.apiKeyRepo = apiKeyRepo;
        this.oauthClientRepo = oauthClientRepo;
        this.authCodeRepo = authCodeRepo;
        this.consentRepo = consentRepo;
        this.tokenRepo = tokenRepo;
        this.usageRepo = usageRepo;
        this.tenantAccess = tenantAccess;
        this.security = security;
        this.jwtSigningKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    // ---------------------------------------------------------------------
    // Developer Profile & Lifecycle
    // ---------------------------------------------------------------------
    @Transactional
    public DeveloperAccount getOrRegisterProfile(String actorEmail, Long orgId, String companyName, String website, String bio) {
        User user = tenantAccess.getUser(actorEmail);
        Long resolvedOrgId = null;
        if (orgId != null) {
            tenantAccess.requireMember(user, orgId);
            resolvedOrgId = orgId;
        } else {
            var memberships = tenantAccess.getActiveMemberships(user.getId());
            if (!memberships.isEmpty()) {
                resolvedOrgId = memberships.get(0).getOrganization().getId();
            }
        }
        Long finalOrgId = resolvedOrgId;
        DeveloperAccount account = devAccountRepo.findByUserId(user.getId()).orElseGet(() -> {
            DeveloperAccount acc = new DeveloperAccount();
            acc.setUserId(user.getId());
            acc.setOrganizationId(finalOrgId);
            acc.setDisplayName(user.getFullName());
            acc.setContactEmail(user.getEmail());
            return acc;
        });
        if (companyName != null && !companyName.isBlank()) account.setCompanyName(companyName.trim());
        if (website != null && !website.isBlank()) account.setWebsite(security.validateSafeAssetUrl(website));
        if (bio != null) account.setBio(bio.trim());
        if (finalOrgId != null) account.setOrganizationId(finalOrgId);
        return devAccountRepo.save(account);
    }

    @Transactional(readOnly = true)
    public DeveloperAccount getProfile(String actorEmail) {
        User user = tenantAccess.getUser(actorEmail);
        return devAccountRepo.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Developer profile not registered yet"));
    }

    @Transactional
    public DeveloperApplication createApplication(
            String actorEmail, Long orgId, String name, String description,
            String appType, List<String> scopes, String homepageUrl, String webhookUrl) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), ORG_ADMIN_ROLES);
        DeveloperAccount account = getOrRegisterProfile(actorEmail, org.getId(), null, null, null);

        if (name == null || name.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Application name is required");
        }
        String normalizedScopes = validateAndJoinScopes(scopes);
        String slugBase = name.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (slugBase.isBlank()) slugBase = "app";
        String uniqueSlug = slugBase + "-" + UUID.randomUUID().toString().substring(0, 6);

        DeveloperApplication app = new DeveloperApplication();
        app.setDeveloperAccountId(account.getId());
        app.setOrganizationId(org.getId());
        app.setName(name.trim());
        app.setSlug(uniqueSlug);
        app.setDescription(description != null ? description.trim() : "");
        app.setAppType(Set.of("API", "OAUTH", "MARKETPLACE").contains(String.valueOf(appType).toUpperCase(Locale.ROOT))
                ? appType.toUpperCase(Locale.ROOT) : "OAUTH");
        app.setStatus("DRAFT");
        app.setScopes(normalizedScopes);
        app.setHomepageUrl(security.validateSafeAssetUrl(homepageUrl));
        if (webhookUrl != null && !webhookUrl.isBlank()) {
            security.validateExternalWebhookUrl(webhookUrl, false);
            app.setWebhookUrl(webhookUrl.trim());
        }
        app = devAppRepo.save(app);
        security.recordAudit(org.getId(), actorEmail, "DEVELOPER", "APP_CREATED", "DEVELOPER_APP",
                String.valueOf(app.getId()), "INFO", "Created developer application '" + app.getName() + "'");
        return app;
    }

    @Transactional
    public DeveloperApplication submitForReview(String actorEmail, Long appId) {
        DeveloperApplication app = requireOwnedApp(actorEmail, appId);
        if (!Set.of("DRAFT", "REJECTED").contains(app.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only DRAFT or REJECTED apps can be submitted for review");
        }
        app.setStatus("PENDING_REVIEW");
        app = devAppRepo.save(app);
        security.recordAudit(app.getOrganizationId(), actorEmail, "DEVELOPER", "APP_SUBMITTED", "DEVELOPER_APP",
                String.valueOf(app.getId()), "INFO", "Submitted app '" + app.getName() + "' for admin approval");
        return app;
    }

    @Transactional
    public DeveloperApplication archiveApplication(String actorEmail, Long appId) {
        DeveloperApplication app = requireOwnedApp(actorEmail, appId);
        app.setStatus("ARCHIVED");
        app = devAppRepo.save(app);
        security.recordAudit(app.getOrganizationId(), actorEmail, "DEVELOPER", "APP_ARCHIVED", "DEVELOPER_APP",
                String.valueOf(app.getId()), "INFO", "Archived developer app #" + app.getId());
        return app;
    }

    @Transactional(readOnly = true)
    public List<DeveloperApplication> listApplications(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());
        return devAppRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId());
    }

    // ---------------------------------------------------------------------
    // Scoped API Keys (reusing Phase 9 api_keys table)
    // ---------------------------------------------------------------------
    @Transactional
    public ApiKeyCreatedDto createApiKey(
            String actorEmail, Long orgId, Long developerAppId, String name,
            List<String> scopes, boolean sandbox, int rateLimitPerMinute, Integer expiresInDays) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), ORG_ADMIN_ROLES);

        if (developerAppId != null) {
            DeveloperApplication app = requireOwnedApp(actorEmail, developerAppId);
            if (!org.getId().equals(app.getOrganizationId())) {
                throw new ApiException(HttpStatus.FORBIDDEN, "App does not belong to target organization");
            }
        }
        String validatedScopes = validateAndJoinScopes(scopes);
        String prefix = sandbox ? "hf_sbx_" : "hf_live_";
        String rawKey = security.generateRandomToken(prefix, 24);
        String displayPrefix = rawKey.substring(0, Math.min(16, rawKey.length()));

        ApiKeyCredential cred = new ApiKeyCredential();
        cred.setOrganizationId(org.getId());
        cred.setDeveloperAppId(developerAppId);
        cred.setCreatedByUserId(actor.getId());
        cred.setName((name == null || name.isBlank()) ? "API Key" : name.trim());
        cred.setKeyPrefix(displayPrefix);
        cred.setKeyHash(security.sha256Hex(rawKey));
        cred.setScopes(validatedScopes);
        cred.setRateLimitPerMinute(Math.max(10, Math.min(rateLimitPerMinute > 0 ? rateLimitPerMinute : 120, 5000)));
        if (expiresInDays != null && expiresInDays > 0) {
            cred.setExpiresAt(Instant.now().plusSeconds(expiresInDays.longValue() * 86_400L));
        }
        cred = apiKeyRepo.save(cred);
        security.recordAudit(org.getId(), actorEmail, "API_KEY", "API_KEY_CREATED", "API_KEY",
                String.valueOf(cred.getId()), "INFO", "Issued scoped API key '" + cred.getName() + "' (" + validatedScopes + ")");
        return new ApiKeyCreatedDto(
                cred.getId(), cred.getOrganizationId(), cred.getDeveloperAppId(), cred.getName(),
                cred.getKeyPrefix(), rawKey, cred.getScopes(), cred.getRateLimitPerMinute(),
                cred.getExpiresAt(), cred.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<ApiKeyViewDto> listApiKeys(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());
        return apiKeyRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .map(k -> new ApiKeyViewDto(
                        k.getId(), k.getOrganizationId(), k.getDeveloperAppId(), k.getName(),
                        k.getKeyPrefix(), k.getScopes(), k.isRevoked(), k.getRateLimitPerMinute(),
                        k.getLastUsedAt(), k.getExpiresAt(), k.getCreatedAt()
                )).toList();
    }

    @Transactional
    public void revokeApiKey(String actorEmail, Long keyId) {
        User actor = tenantAccess.getUser(actorEmail);
        ApiKeyCredential cred = apiKeyRepo.findById(keyId)
                .orElseThrow(() -> new ResourceNotFoundException("API key not found"));
        tenantAccess.requireOrgRole(actor, cred.getOrganizationId(), ORG_ADMIN_ROLES);
        cred.setRevoked(true);
        apiKeyRepo.save(cred);
        security.recordAudit(cred.getOrganizationId(), actorEmail, "API_KEY", "API_KEY_REVOKED", "API_KEY",
                String.valueOf(cred.getId()), "WARN", "Revoked API key '" + cred.getName() + "'");
    }

    // ---------------------------------------------------------------------
    // OAuth 2.0 Client Registration, PKCE Authorization, Token Rotation & Revocation
    // ---------------------------------------------------------------------
    @Transactional
    public OAuthClientCreatedDto registerOAuthClient(
            String actorEmail, Long orgId, Long developerAppId, String clientName,
            List<String> redirectUris, List<String> allowedScopes, boolean pkceRequired) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), ORG_ADMIN_ROLES);
        DeveloperApplication app = requireOwnedApp(actorEmail, developerAppId);
        if (!org.getId().equals(app.getOrganizationId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Application belongs to another organization");
        }
        if (redirectUris == null || redirectUris.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "At least one exact redirect URI is required");
        }
        List<String> cleanUris = new ArrayList<>();
        for (String rawUri : redirectUris) {
            cleanUris.add(validateRedirectUriSyntax(rawUri));
        }
        String joinedScopes = validateAndJoinScopes(allowedScopes);

        String clientId = "hf_cid_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        String rawSecret = security.generateRandomToken("hf_csec_", 24);

        OAuthClient client = new OAuthClient();
        client.setDeveloperAppId(app.getId());
        client.setOrganizationId(org.getId());
        client.setClientId(clientId);
        client.setClientSecretHash(security.sha256Hex(rawSecret));
        client.setClientSecretPrefix(rawSecret.substring(0, 14));
        client.setClientName(clientName != null && !clientName.isBlank() ? clientName.trim() : app.getName());
        client.setRedirectUris(String.join(",", cleanUris));
        client.setAllowedScopes(joinedScopes);
        client.setPkceRequired(pkceRequired);
        client.setStatus("ACTIVE");
        client = oauthClientRepo.save(client);

        security.recordAudit(org.getId(), actorEmail, "OAUTH", "OAUTH_CLIENT_CREATED", "OAUTH_CLIENT",
                client.getClientId(), "INFO", "Registered OAuth client '" + client.getClientName() + "'");
        return new OAuthClientCreatedDto(
                client.getId(), client.getDeveloperAppId(), client.getOrganizationId(),
                client.getClientId(), client.getClientSecretPrefix(), rawSecret,
                client.getClientName(), cleanUris, Arrays.asList(joinedScopes.split(",")),
                client.isPkceRequired(), client.getStatus()
        );
    }

    @Transactional(readOnly = true)
    public List<OAuthClientViewDto> listOAuthClients(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());
        return oauthClientRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId()).stream()
                .map(c -> new OAuthClientViewDto(
                        c.getId(), c.getDeveloperAppId(), c.getOrganizationId(), c.getClientId(),
                        c.getClientSecretPrefix(), c.getClientName(),
                        Arrays.asList(c.getRedirectUris().split(",")),
                        Arrays.asList(c.getAllowedScopes().split(",")),
                        c.isPkceRequired(), c.getStatus(), c.getCreatedAt()
                )).toList();
    }

    /**
     * Authorizes an OAuth 2.0 client after verifying user membership, exact redirect URI match,
     * state, PKCE challenge, and approved app status.
     */
    @Transactional
    public AuthorizeResponseDto authorizeClient(
            String actorEmail, Long organizationId, String clientId, String redirectUri,
            List<String> requestedScopes, String state, String codeChallenge, String codeChallengeMethod, boolean approve) {
        User user = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(user, organizationId);
        tenantAccess.requireMember(user, org.getId());

        if (!approve) {
            throw new ApiException(HttpStatus.FORBIDDEN, "User denied OAuth consent");
        }
        if (state == null || state.isBlank() || state.length() < 8) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "OAuth state parameter (min 8 chars) is required to prevent CSRF");
        }
        OAuthClient client = oauthClientRepo.findByClientId(clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Unknown OAuth client"));
        if (!"ACTIVE".equals(client.getStatus())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "OAuth client is suspended or inactive");
        }
        DeveloperApplication app = devAppRepo.findById(client.getDeveloperAppId())
                .orElseThrow(() -> new ResourceNotFoundException("Developer application not found"));
        if ("SUSPENDED".equals(app.getStatus()) || "REJECTED".equals(app.getStatus()) || "ARCHIVED".equals(app.getStatus())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "OAuth application status '" + app.getStatus() + "' cannot authorize tokens");
        }
        // Exact redirect URI match prevents open redirect attacks
        Set<String> registeredUris = new HashSet<>(Arrays.asList(client.getRedirectUris().split(",")));
        if (redirectUri == null || !registeredUris.contains(redirectUri.trim())) {
            security.recordAudit(org.getId(), actorEmail, "OAUTH", "REDIRECT_URI_MISMATCH", "OAUTH_CLIENT",
                    clientId, "HIGH", "Blocked mismatched redirect_uri: " + redirectUri);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid redirect_uri: exact match required");
        }

        if (client.isPkceRequired()) {
            if (codeChallenge == null || codeChallenge.isBlank() || !"S256".equalsIgnoreCase(codeChallengeMethod)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "PKCE S256 code_challenge is required for this client");
            }
        }

        Set<String> clientAllowed = new HashSet<>(Arrays.asList(client.getAllowedScopes().split(",")));
        List<String> finalScopes = new ArrayList<>();
        for (String s : (requestedScopes != null ? requestedScopes : List.<String>of())) {
            String trimmed = s.trim();
            if (!clientAllowed.contains(trimmed)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Requested scope not permitted for client: " + trimmed);
            }
            finalScopes.add(trimmed);
        }
        if (finalScopes.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "At least one valid scope must be requested");
        }

        String joined = String.join(",", finalScopes);
        OAuthConsent consent = consentRepo.findByClientIdAndUserIdAndOrganizationId(clientId, user.getId(), org.getId())
                .orElseGet(OAuthConsent::new);
        consent.setClientId(clientId);
        consent.setUserId(user.getId());
        consent.setOrganizationId(org.getId());
        consent.setGrantedScopes(joined);
        consent.setRevoked(false);
        consent.setGrantedAt(Instant.now());
        consent.setRevokedAt(null);
        consentRepo.save(consent);

        String rawCode = security.generateRandomToken("hfac_", 24);
        Instant expiresAt = Instant.now().plusSeconds(300);
        OAuthAuthorizationCode codeEntity = new OAuthAuthorizationCode();
        codeEntity.setClientId(clientId);
        codeEntity.setUserId(user.getId());
        codeEntity.setOrganizationId(org.getId());
        codeEntity.setCodeHash(security.sha256Hex(rawCode));
        codeEntity.setRedirectUri(redirectUri.trim());
        codeEntity.setScopes(joined);
        codeEntity.setStateValue(state.trim());
        codeEntity.setCodeChallenge(codeChallenge);
        codeEntity.setCodeChallengeMethod(codeChallengeMethod != null ? codeChallengeMethod.toUpperCase(Locale.ROOT) : "S256");
        codeEntity.setExpiresAt(expiresAt);
        authCodeRepo.save(codeEntity);

        security.recordAudit(org.getId(), actorEmail, "OAUTH", "AUTH_CODE_ISSUED", "OAUTH_CLIENT",
                clientId, "INFO", "Granted scopes [" + joined + "]");
        return new AuthorizeResponseDto(rawCode, redirectUri.trim(), state.trim(), finalScopes, expiresAt);
    }

    /**
     * Exchanges authorization_code (with PKCE + client secret verification) or refresh_token (with rotation & reuse detection).
     */
    @Transactional
    public OAuthTokenResponseDto exchangeToken(
            String grantType, String clientId, String clientSecret,
            String code, String redirectUri, String codeVerifier, String refreshToken) {
        OAuthClient client = oauthClientRepo.findByClientId(clientId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid OAuth client_id"));
        if (!"ACTIVE".equals(client.getStatus())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "OAuth client is not active");
        }
        if (clientSecret == null || !security.constantTimeEquals(client.getClientSecretHash(), security.sha256Hex(clientSecret))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid client_secret");
        }

        if ("authorization_code".equalsIgnoreCase(grantType)) {
            if (code == null || code.isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Authorization code is required");
            }
            OAuthAuthorizationCode authCode = authCodeRepo.findByCodeHash(security.sha256Hex(code))
                    .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid authorization code"));
            if (!authCode.getClientId().equals(clientId)) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "Authorization code does not belong to this client");
            }
            if (authCode.isUsed()) {
                // Authorization code replay detected: revoke active tokens for this user+client+org
                revokeClientSession(clientId, authCode.getUserId(), authCode.getOrganizationId());
                throw new ApiException(HttpStatus.UNAUTHORIZED, "Authorization code already used");
            }
            if (authCode.getExpiresAt().isBefore(Instant.now())) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "Authorization code expired");
            }
            if (redirectUri == null || !authCode.getRedirectUri().equals(redirectUri.trim())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "redirect_uri does not match authorization request");
            }
            if (client.isPkceRequired()) {
                if (codeVerifier == null || codeVerifier.isBlank()) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "PKCE code_verifier is required");
                }
                String computed = security.computePkceS256Challenge(codeVerifier);
                if (!security.constantTimeEquals(computed, authCode.getCodeChallenge())) {
                    throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid PKCE code_verifier");
                }
            }
            authCode.setUsed(true);
            authCodeRepo.save(authCode);
            return issueOAuthTokenPair(client, authCode.getUserId(), authCode.getOrganizationId(), authCode.getScopes());
        }

        if ("refresh_token".equalsIgnoreCase(grantType)) {
            if (refreshToken == null || refreshToken.isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "refresh_token is required");
            }
            OAuthTokenRecord existing = tokenRepo.findByRefreshTokenHash(security.sha256Hex(refreshToken))
                    .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid refresh_token"));
            if (!existing.getClientId().equals(clientId)) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "refresh_token client mismatch");
            }
            if (existing.isRevoked()) {
                // Refresh token reuse detection — revoke entire client/user/org token chain
                revokeClientSession(clientId, existing.getUserId(), existing.getOrganizationId());
                security.recordAudit(existing.getOrganizationId(), clientId, "OAUTH", "REFRESH_TOKEN_REUSE",
                        "OAUTH_CLIENT", clientId, "HIGH", "Revoked token family after refresh token reuse attempt");
                throw new ApiException(HttpStatus.UNAUTHORIZED, "Refresh token revoked; session terminated");
            }
            if (existing.getRefreshExpiresAt().isBefore(Instant.now())) {
                existing.setRevoked(true);
                tokenRepo.save(existing);
                throw new ApiException(HttpStatus.UNAUTHORIZED, "Refresh token expired");
            }
            OAuthTokenResponseDto rotated = issueOAuthTokenPair(client, existing.getUserId(), existing.getOrganizationId(), existing.getScopes());
            existing.setRevoked(true);
            existing.setReplacedByHash(security.sha256Hex(rotated.refreshToken()));
            tokenRepo.save(existing);
            return rotated;
        }

        throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported grant_type: " + grantType);
    }

    @Transactional
    public void revokeToken(String actorEmail, Long orgId, String tokenValue, String jti) {
        if (tokenValue != null && !tokenValue.isBlank()) {
            tokenRepo.findByRefreshTokenHash(security.sha256Hex(tokenValue)).ifPresent(rec -> {
                rec.setRevoked(true);
                tokenRepo.save(rec);
                security.recordAudit(rec.getOrganizationId(), actorEmail, "OAUTH", "TOKEN_REVOKED",
                        "OAUTH_TOKEN", rec.getAccessTokenJti(), "INFO", "Revoked OAuth token via refresh_token");
            });
            return;
        }
        if (jti != null && !jti.isBlank()) {
            OAuthTokenRecord rec = tokenRepo.findByAccessTokenJti(jti)
                    .orElseThrow(() -> new ResourceNotFoundException("Token not found"));
            if (orgId != null && !orgId.equals(rec.getOrganizationId())) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Token belongs to another organization");
            }
            rec.setRevoked(true);
            tokenRepo.save(rec);
            security.recordAudit(rec.getOrganizationId(), actorEmail, "OAUTH", "TOKEN_REVOKED",
                    "OAUTH_TOKEN", jti, "INFO", "Revoked OAuth token");
        }
    }

    @Transactional(readOnly = true)
    public Optional<OAuthTokenRecord> validateOAuthAccessToken(String bearerJwt) {
        try {
            Claims claims = Jwts.parser().verifyWith(jwtSigningKey).build().parseSignedClaims(bearerJwt).getPayload();
            if (!"oauth_access".equals(claims.get("token_type"))) {
                return Optional.empty();
            }
            String jti = claims.getId();
            if (jti == null) return Optional.empty();
            return tokenRepo.findByAccessTokenJti(jti)
                    .filter(rec -> !rec.isRevoked() && rec.getExpiresAt().isAfter(Instant.now()));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getUsageAnalytics(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());
        List<ApiUsageRecord> records = usageRepo.findTop100ByOrganizationIdOrderByCreatedAtDesc(org.getId());
        long total = usageRepo.countByOrganizationId(org.getId());
        long errors = usageRepo.countByOrganizationIdAndStatusCodeGreaterThanEqual(org.getId(), 400);
        double errorRate = total == 0 ? 0.0 : Math.round((errors * 10000.0) / total) / 100.0;
        List<ApiUsageRecord> recentErrors = records.stream().filter(r -> r.getStatusCode() >= 400).limit(20).toList();
        return Map.of(
                "organizationId", org.getId(),
                "totalRequests", total,
                "errorRequests", errors,
                "errorRatePercent", errorRate,
                "recentCalls", records,
                "recentErrors", recentErrors
        );
    }

    private OAuthTokenResponseDto issueOAuthTokenPair(OAuthClient client, Long userId, Long orgId, String scopes) {
        Instant now = Instant.now();
        Instant accessExp = now.plusSeconds(client.getAccessTokenTtlSeconds());
        Instant refreshExp = now.plusSeconds(client.getRefreshTokenTtlSeconds());
        String jti = "hfoa_" + UUID.randomUUID().toString().replace("-", "");
        String rawRefresh = security.generateRandomToken("hfor_", 32);

        String jwt = Jwts.builder()
                .id(jti)
                .subject("oauth:" + client.getClientId() + ":" + userId)
                .claim("token_type", "oauth_access")
                .claim("client_id", client.getClientId())
                .claim("org_id", orgId)
                .claim("uid", userId)
                .claim("scope", scopes)
                .issuedAt(Date.from(now))
                .expiration(Date.from(accessExp))
                .signWith(jwtSigningKey)
                .compact();

        OAuthTokenRecord rec = new OAuthTokenRecord();
        rec.setClientId(client.getClientId());
        rec.setUserId(userId);
        rec.setOrganizationId(orgId);
        rec.setAccessTokenJti(jti);
        rec.setRefreshTokenHash(security.sha256Hex(rawRefresh));
        rec.setScopes(scopes);
        rec.setExpiresAt(accessExp);
        rec.setRefreshExpiresAt(refreshExp);
        tokenRepo.save(rec);

        return new OAuthTokenResponseDto(
                jwt, rawRefresh, "Bearer", client.getAccessTokenTtlSeconds(), scopes, orgId, client.getClientId()
        );
    }

    private void revokeClientSession(String clientId, Long userId, Long orgId) {
        for (OAuthTokenRecord r : tokenRepo.findByClientIdAndUserIdAndOrganizationId(clientId, userId, orgId)) {
            r.setRevoked(true);
            tokenRepo.save(r);
        }
    }

    private DeveloperApplication requireOwnedApp(String actorEmail, Long appId) {
        User actor = tenantAccess.getUser(actorEmail);
        DeveloperApplication app = devAppRepo.findById(appId)
                .orElseThrow(() -> new ResourceNotFoundException("Developer application not found"));
        tenantAccess.requireMember(actor, app.getOrganizationId());
        return app;
    }

    private String validateRedirectUriSyntax(String rawUri) {
        if (rawUri == null || rawUri.isBlank() || rawUri.contains("*")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Wildcard or blank redirect URIs are not permitted");
        }
        try {
            URI u = URI.create(rawUri.trim());
            String scheme = u.getScheme() != null ? u.getScheme().toLowerCase(Locale.ROOT) : "";
            boolean isLocalHttp = "http".equals(scheme) && ("localhost".equalsIgnoreCase(u.getHost()) || "127.0.0.1".equals(u.getHost()));
            if (!"https".equals(scheme) && !isLocalHttp) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "OAuth redirect URI must use https:// (or http://localhost for local dev)");
            }
            if (u.getFragment() != null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Fragments (#) are prohibited in OAuth redirect URIs");
            }
            return u.toString();
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid redirect URI: " + rawUri);
        }
    }

    private String validateAndJoinScopes(List<String> scopes) {
        if (scopes == null || scopes.isEmpty()) {
            return "jobs:read,candidates:read";
        }
        List<String> clean = new ArrayList<>();
        for (String s : scopes) {
            String trimmed = s.trim();
            if (!SUPPORTED_SCOPES.contains(trimmed)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported API scope: " + trimmed);
            }
            if (!clean.contains(trimmed)) clean.add(trimmed);
        }
        return String.join(",", clean);
    }
}
