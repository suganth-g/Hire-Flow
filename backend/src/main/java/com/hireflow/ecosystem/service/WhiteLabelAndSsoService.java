package com.hireflow.ecosystem.service;

import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.ecosystem.entity.CustomDomain;
import com.hireflow.ecosystem.entity.SsoConfiguration;
import com.hireflow.ecosystem.entity.WhiteLabelConfiguration;
import com.hireflow.ecosystem.repository.CustomDomainRepository;
import com.hireflow.ecosystem.repository.SsoConfigurationRepository;
import com.hireflow.ecosystem.repository.WhiteLabelConfigurationRepository;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.repository.OrganizationRepository;
import com.hireflow.enterprise.service.TenantAccessService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.InitialDirContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.ByteArrayInputStream;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Enterprise White-Label Customization (versioned Draft/Publish/Rollback with CSS/XSS defense),
 * Custom Domain DNS/TLS Verification, and Enterprise SSO (OIDC / SAML 2.0 / Entra ID / Google Workspace).
 */
@Service
public class WhiteLabelAndSsoService {

    private static final Set<String> BRANDING_ROLES = Set.of("ORG_ADMIN", "ADMIN");
    private static final Pattern DOMAIN_PATTERN = Pattern.compile("^(?=.{3,253}$)([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}$");

    public record PublicBrandingDto(
            Long organizationId, String brandName, String logoUrl, String faviconUrl,
            String primaryColor, String secondaryColor, String surfaceColor, String textColor,
            String loginHeadline, String loginSubheadline, String candidatePortalTitle, String footerText
    ) {}

    public record SsoViewDto(
            Long id, Long organizationId, String providerType, String displayName,
            String issuerUri, String authorizationEndpoint, String tokenEndpoint, String jwksUri,
            String ssoLoginUrl, String entityId, String clientId, boolean clientSecretConfigured,
            boolean certificateConfigured, String verifiedDomain, boolean domainVerified,
            boolean enforceSso, boolean allowPasswordFallback, String attributeMappingJson,
            String roleMappingJson, String status, Instant verifiedAt, String lastError, Instant updatedAt
    ) {}

    private final WhiteLabelConfigurationRepository brandingRepo;
    private final CustomDomainRepository domainRepo;
    private final SsoConfigurationRepository ssoRepo;
    private final OrganizationRepository orgRepo;
    private final TenantAccessService tenantAccess;
    private final EcosystemSecurityService security;

    public WhiteLabelAndSsoService(
            WhiteLabelConfigurationRepository brandingRepo,
            CustomDomainRepository domainRepo,
            SsoConfigurationRepository ssoRepo,
            OrganizationRepository orgRepo,
            TenantAccessService tenantAccess,
            EcosystemSecurityService security) {
        this.brandingRepo = brandingRepo;
        this.domainRepo = domainRepo;
        this.ssoRepo = ssoRepo;
        this.orgRepo = orgRepo;
        this.tenantAccess = tenantAccess;
        this.security = security;
    }

    // ---------------------------------------------------------------------
    // White-Label Branding
    // ---------------------------------------------------------------------
    @Transactional(readOnly = true)
    public List<WhiteLabelConfiguration> listBrandingVersions(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());
        return brandingRepo.findByOrganizationIdOrderByVersionDesc(org.getId());
    }

    @Transactional
    public WhiteLabelConfiguration saveBrandingDraft(
            String actorEmail, Long orgId, String brandName, String logoUrl, String faviconUrl,
            String primaryColor, String secondaryColor, String surfaceColor, String textColor,
            String loginHeadline, String loginSubheadline, String candidatePortalTitle,
            String emailHeaderText, String reportFooterText, String footerText) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), BRANDING_ROLES);

        int nextVersion = brandingRepo.findByOrganizationIdOrderByVersionDesc(org.getId()).stream()
                .mapToInt(WhiteLabelConfiguration::getVersion).max().orElse(0) + 1;

        WhiteLabelConfiguration cfg = new WhiteLabelConfiguration();
        cfg.setOrganizationId(org.getId());
        cfg.setVersion(nextVersion);
        cfg.setStatus("DRAFT");
        cfg.setBrandName(Optional.ofNullable(security.sanitizeBrandingText(brandName, 120)).orElse(org.getName()));
        cfg.setLogoUrl(security.validateSafeAssetUrl(logoUrl));
        cfg.setFaviconUrl(security.validateSafeAssetUrl(faviconUrl));
        cfg.setPrimaryColor(security.validateHexColor(primaryColor, "#2563EB"));
        cfg.setSecondaryColor(security.validateHexColor(secondaryColor, "#F8FAFC"));
        cfg.setSurfaceColor(security.validateHexColor(surfaceColor, "#FFFFFF"));
        cfg.setTextColor(security.validateHexColor(textColor, "#0F172A"));
        cfg.setLoginHeadline(security.sanitizeBrandingText(loginHeadline, 200));
        cfg.setLoginSubheadline(security.sanitizeBrandingText(loginSubheadline, 300));
        cfg.setCandidatePortalTitle(security.sanitizeBrandingText(candidatePortalTitle, 150));
        cfg.setEmailHeaderText(security.sanitizeBrandingText(emailHeaderText, 200));
        cfg.setReportFooterText(security.sanitizeBrandingText(reportFooterText, 300));
        cfg.setFooterText(security.sanitizeBrandingText(footerText, 300));
        cfg.setCreatedByEmail(actorEmail);
        cfg = brandingRepo.save(cfg);

        security.recordAudit(org.getId(), actorEmail, "WHITE_LABEL", "BRANDING_DRAFT_SAVED",
                "WHITE_LABEL", String.valueOf(cfg.getId()), "INFO", "Saved branding draft v" + nextVersion);
        return cfg;
    }

    @Transactional
    public WhiteLabelConfiguration publishBranding(String actorEmail, Long orgId, Long configId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), BRANDING_ROLES);

        WhiteLabelConfiguration target = brandingRepo.findByIdAndOrganizationId(configId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Branding configuration not found in organization"));

        for (WhiteLabelConfiguration existing : brandingRepo.findByOrganizationIdOrderByVersionDesc(org.getId())) {
            if ("PUBLISHED".equals(existing.getStatus()) && !existing.getId().equals(target.getId())) {
                existing.setStatus("ARCHIVED");
                brandingRepo.save(existing);
            }
        }
        target.setStatus("PUBLISHED");
        target.setPublishedAt(Instant.now());
        target = brandingRepo.save(target);

        security.recordAudit(org.getId(), actorEmail, "WHITE_LABEL", "BRANDING_PUBLISHED",
                "WHITE_LABEL", String.valueOf(target.getId()), "INFO", "Published branding v" + target.getVersion());
        return target;
    }

    @Transactional
    public WhiteLabelConfiguration rollbackBranding(String actorEmail, Long orgId, Long targetVersionId) {
        return publishBranding(actorEmail, orgId, targetVersionId);
    }

    @Transactional(readOnly = true)
    public PublicBrandingDto getPublicBranding(String orgSlug, String domainName) {
        Long orgId = null;
        if (domainName != null && !domainName.isBlank()) {
            Optional<CustomDomain> dom = domainRepo.findByDomainNameIgnoreCase(domainName.trim());
            if (dom.isPresent() && "ACTIVE".equals(dom.get().getStatus()) && dom.get().isDnsVerified()) {
                orgId = dom.get().getOrganizationId();
            }
        }
        if (orgId == null && orgSlug != null && !orgSlug.isBlank()) {
            orgId = orgRepo.findBySlug(orgSlug.trim()).map(Organization::getId).orElse(null);
        }
        if (orgId != null) {
            Optional<WhiteLabelConfiguration> pub = brandingRepo.findFirstByOrganizationIdAndStatusOrderByVersionDesc(orgId, "PUBLISHED");
            if (pub.isPresent()) {
                WhiteLabelConfiguration w = pub.get();
                return new PublicBrandingDto(
                        w.getOrganizationId(), w.getBrandName(), w.getLogoUrl(), w.getFaviconUrl(),
                        w.getPrimaryColor(), w.getSecondaryColor(), w.getSurfaceColor(), w.getTextColor(),
                        w.getLoginHeadline(), w.getLoginSubheadline(), w.getCandidatePortalTitle(), w.getFooterText()
                );
            }
        }
        return new PublicBrandingDto(
                null, "HireFlow", "/hireflow-logo.jpg", "/hireflow-logo.jpg", "#2563EB", "#F8FAFC", "#FFFFFF", "#0F172A",
                "Smart Hiring. Better Talent. Faster Decisions.",
                "Enterprise recruitment, coding assessment, and live interview platform",
                "HireFlow Candidate Portal",
                "HireFlow Enterprise SaaS"
        );
    }

    // ---------------------------------------------------------------------
    // Custom Domains (Real DNS TXT Verification + TLS Probe)
    // ---------------------------------------------------------------------
    @Transactional
    public CustomDomain registerCustomDomain(String actorEmail, Long orgId, String rawDomain) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), BRANDING_ROLES);

        String domain = rawDomain != null ? rawDomain.trim().toLowerCase(Locale.ROOT) : "";
        if (!DOMAIN_PATTERN.matcher(domain).matches() || domain.endsWith(".local") || domain.endsWith(".internal")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid custom domain hostname: " + domain);
        }
        if (domainRepo.findByDomainNameIgnoreCase(domain).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Domain is already registered");
        }

        CustomDomain cd = new CustomDomain();
        cd.setOrganizationId(org.getId());
        cd.setDomainName(domain);
        cd.setVerificationToken("hireflow-domain-verification=" + UUID.randomUUID().toString().replace("-", ""));
        cd.setVerificationMethod("TXT");
        cd.setDnsVerified(false);
        cd.setTlsStatus("NOT_PROVISIONED");
        cd.setStatus("PENDING_DNS");
        cd = domainRepo.save(cd);

        security.recordAudit(org.getId(), actorEmail, "CUSTOM_DOMAIN", "DOMAIN_REGISTERED",
                "CUSTOM_DOMAIN", cd.getDomainName(), "INFO", "Registered custom domain pending DNS TXT verification");
        return cd;
    }

    @Transactional(readOnly = true)
    public List<CustomDomain> listDomains(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());
        return domainRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId());
    }

    /**
     * Performs real DNS TXT lookup (_hireflow.<domain> or apex <domain>) and HTTPS TLS check.
     * Never activates a domain unless DNS TXT ownership verification succeeds.
     */
    @Transactional
    public CustomDomain verifyCustomDomain(String actorEmail, Long domainId) {
        User actor = tenantAccess.getUser(actorEmail);
        CustomDomain cd = domainRepo.findById(domainId)
                .orElseThrow(() -> new ResourceNotFoundException("Custom domain not found"));
        tenantAccess.requireOrgRole(actor, cd.getOrganizationId(), BRANDING_ROLES);

        boolean txtFound = lookupTxtRecord(cd.getDomainName(), cd.getVerificationToken())
                || lookupTxtRecord("_hireflow." + cd.getDomainName(), cd.getVerificationToken());
        cd.setLastCheckedAt(Instant.now());

        if (!txtFound) {
            cd.setDnsVerified(false);
            cd.setStatus("PENDING_DNS");
            cd.setTlsStatus("NOT_PROVISIONED");
            cd.setLastCheckDetails("TXT record '" + cd.getVerificationToken() + "' not found on " + cd.getDomainName() + " or _hireflow." + cd.getDomainName());
            return domainRepo.save(cd);
        }

        cd.setDnsVerified(true);
        boolean tlsOk = probeHttpsTls(cd.getDomainName());
        if (tlsOk) {
            cd.setTlsStatus("VERIFIED_EXTERNAL");
            cd.setStatus("ACTIVE");
            cd.setActivatedAt(Instant.now());
            cd.setLastCheckDetails("DNS TXT verified and TLS 443 handshake succeeded");
        } else {
            cd.setTlsStatus("PENDING");
            cd.setStatus("VERIFIED");
            cd.setLastCheckDetails("DNS TXT verified; TLS port 443 handshake not yet reachable (domain remains non-active until TLS succeeds)");
        }
        cd = domainRepo.save(cd);
        security.recordAudit(cd.getOrganizationId(), actorEmail, "CUSTOM_DOMAIN", "DOMAIN_VERIFICATION_CHECK",
                "CUSTOM_DOMAIN", cd.getDomainName(), "INFO", "status=" + cd.getStatus() + ", tls=" + cd.getTlsStatus());
        return cd;
    }

    @Transactional
    public CustomDomain suspendDomain(String actorEmail, Long domainId) {
        User actor = tenantAccess.getUser(actorEmail);
        CustomDomain cd = domainRepo.findById(domainId)
                .orElseThrow(() -> new ResourceNotFoundException("Custom domain not found"));
        tenantAccess.requireOrgRole(actor, cd.getOrganizationId(), BRANDING_ROLES);
        cd.setStatus("SUSPENDED");
        cd = domainRepo.save(cd);
        security.recordAudit(cd.getOrganizationId(), actorEmail, "CUSTOM_DOMAIN", "DOMAIN_SUSPENDED",
                "CUSTOM_DOMAIN", cd.getDomainName(), "WARN", "Suspended custom domain");
        return cd;
    }

    // ---------------------------------------------------------------------
    // Enterprise SSO (OIDC, SAML 2.0, Microsoft Entra ID, Google Workspace)
    // ---------------------------------------------------------------------
    @Transactional(readOnly = true)
    public SsoViewDto getSsoConfig(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), BRANDING_ROLES);
        SsoConfiguration cfg = ssoRepo.findByOrganizationId(org.getId())
                .orElseGet(() -> {
                    SsoConfiguration empty = new SsoConfiguration();
                    empty.setOrganizationId(org.getId());
                    empty.setDisplayName(org.getName() + " SSO");
                    return empty;
                });
        return toSsoDto(cfg);
    }

    @Transactional
    public SsoViewDto saveSsoConfig(
            String actorEmail, Long orgId, String providerType, String displayName,
            String issuerUri, String authorizationEndpoint, String tokenEndpoint, String jwksUri,
            String ssoLoginUrl, String entityId, String clientId, String clientSecret,
            String x509CertificatePem, String verifiedDomain, boolean enforceSso,
            boolean allowPasswordFallback, String attributeMappingJson, String roleMappingJson) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), BRANDING_ROLES);

        String pType = providerType != null ? providerType.trim().toUpperCase(Locale.ROOT) : "OIDC";
        if (!Set.of("OIDC", "SAML2", "ENTRA_ID", "GOOGLE_WORKSPACE").contains(pType)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported SSO provider type: " + pType);
        }

        if (issuerUri != null && !issuerUri.isBlank() && !issuerUri.trim().startsWith("https://")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SSO issuer URI must use HTTPS");
        }
        if (x509CertificatePem != null && !x509CertificatePem.isBlank()) {
            validateX509Certificate(x509CertificatePem);
        }

        SsoConfiguration cfg = ssoRepo.findByOrganizationId(org.getId()).orElseGet(() -> {
            SsoConfiguration created = new SsoConfiguration();
            created.setOrganizationId(org.getId());
            return created;
        });

        cfg.setProviderType(pType);
        cfg.setDisplayName((displayName != null && !displayName.isBlank()) ? displayName.trim() : org.getName() + " " + pType);
        cfg.setIssuerUri(trimOrNull(issuerUri));
        cfg.setAuthorizationEndpoint(trimOrNull(authorizationEndpoint));
        cfg.setTokenEndpoint(trimOrNull(tokenEndpoint));
        cfg.setJwksUri(trimOrNull(jwksUri));
        cfg.setSsoLoginUrl(trimOrNull(ssoLoginUrl));
        cfg.setEntityId(trimOrNull(entityId));
        cfg.setClientId(trimOrNull(clientId));
        if (clientSecret != null && !clientSecret.isBlank()) {
            cfg.setEncryptedClientSecret(security.encryptSecret(clientSecret.trim()));
        }
        if (x509CertificatePem != null && !x509CertificatePem.isBlank()) {
            cfg.setX509CertificatePem(x509CertificatePem.trim());
        }

        if (verifiedDomain != null && !verifiedDomain.isBlank()) {
            String dom = verifiedDomain.trim().toLowerCase(Locale.ROOT);
            cfg.setVerifiedDomain(dom);
            boolean orgOwnsVerifiedDomain = domainRepo.findByDomainNameIgnoreCase(dom)
                    .map(d -> d.getOrganizationId().equals(org.getId()) && d.isDnsVerified())
                    .orElse(false);
            cfg.setDomainVerified(orgOwnsVerifiedDomain);
        }

        cfg.setAttributeMappingJson(attributeMappingJson);
        cfg.setRoleMappingJson(roleMappingJson);
        // Never allow disabling existing password auth before SSO is verified
        if (enforceSso && !"VERIFIED".equals(cfg.getStatus()) && !"ACTIVE".equals(cfg.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot enforce SSO before configuration passes verification");
        }
        cfg.setEnforceSso(enforceSso);
        cfg.setAllowPasswordFallback(!"ACTIVE".equals(cfg.getStatus()) || allowPasswordFallback);
        if (!"ACTIVE".equals(cfg.getStatus())) {
            cfg.setStatus("DRAFT");
        }

        cfg = ssoRepo.save(cfg);
        security.recordAudit(org.getId(), actorEmail, "SSO", "SSO_CONFIG_SAVED",
                "SSO_CONFIG", String.valueOf(cfg.getId()), "INFO", "Saved " + pType + " SSO draft");
        return toSsoDto(cfg);
    }

    @Transactional
    public SsoViewDto verifySsoConfiguration(String actorEmail, Long orgId, boolean activate) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), BRANDING_ROLES);

        SsoConfiguration cfg = ssoRepo.findByOrganizationId(org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("SSO configuration not found"));

        if ("SAML2".equals(cfg.getProviderType())) {
            if (cfg.getEntityId() == null || cfg.getSsoLoginUrl() == null || cfg.getX509CertificatePem() == null) {
                cfg.setLastError("SAML 2.0 requires entityId, ssoLoginUrl, and valid X.509 certificate");
                ssoRepo.save(cfg);
                throw new ApiException(HttpStatus.BAD_REQUEST, cfg.getLastError());
            }
            validateX509Certificate(cfg.getX509CertificatePem());
        } else {
            if (cfg.getIssuerUri() == null || cfg.getClientId() == null || cfg.getAuthorizationEndpoint() == null) {
                cfg.setLastError("OIDC / Entra ID / Google Workspace requires HTTPS issuerUri, authorizationEndpoint, and clientId");
                ssoRepo.save(cfg);
                throw new ApiException(HttpStatus.BAD_REQUEST, cfg.getLastError());
            }
        }
        if (cfg.getVerifiedDomain() == null || !cfg.isDomainVerified()) {
            cfg.setLastError("Verified organization domain ownership is required before activating SSO");
            ssoRepo.save(cfg);
            throw new ApiException(HttpStatus.PRECONDITION_FAILED, cfg.getLastError());
        }

        cfg.setLastError(null);
        cfg.setVerifiedAt(Instant.now());
        cfg.setStatus(activate ? "ACTIVE" : "VERIFIED");
        cfg = ssoRepo.save(cfg);
        security.recordAudit(org.getId(), actorEmail, "SSO", "SSO_VERIFIED",
                "SSO_CONFIG", String.valueOf(cfg.getId()), "INFO", "SSO status=" + cfg.getStatus());
        return toSsoDto(cfg);
    }

    /**
     * Validates OIDC callback security invariants (state, nonce, issuer, audience).
     */
    public void validateOidcCallbackClaims(
            SsoConfiguration cfg, String expectedState, String receivedState,
            String expectedNonce, String tokenNonce, String tokenIssuer, String tokenAudience) {
        if (expectedState == null || !security.constantTimeEquals(expectedState, receivedState)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "OIDC state mismatch (CSRF protection)");
        }
        if (expectedNonce == null || !security.constantTimeEquals(expectedNonce, tokenNonce)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "OIDC nonce mismatch (replay protection)");
        }
        if (cfg.getIssuerUri() == null || !cfg.getIssuerUri().equals(tokenIssuer)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "OIDC issuer mismatch");
        }
        if (cfg.getClientId() == null || !cfg.getClientId().equals(tokenAudience)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "OIDC audience mismatch");
        }
    }

    /**
     * Validates SAML 2.0 assertion metadata invariants (issuer, audience, signature presence, cert validity).
     */
    public void validateSamlAssertionMetadata(
            SsoConfiguration cfg, String assertionIssuer, String assertionAudience, boolean signatureVerified) {
        if (!signatureVerified) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "SAML assertion XML signature validation failed");
        }
        if (cfg.getEntityId() == null || !cfg.getEntityId().equals(assertionIssuer)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "SAML assertion issuer mismatch");
        }
        if (assertionAudience == null || assertionAudience.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "SAML assertion audience missing");
        }
        if (cfg.getX509CertificatePem() != null) {
            validateX509Certificate(cfg.getX509CertificatePem());
        }
    }

    public X509Certificate validateX509Certificate(String pem) {
        try {
            String clean = pem.replace("-----BEGIN CERTIFICATE-----", "")
                    .replace("-----END CERTIFICATE-----", "")
                    .replaceAll("\\s+", "");
            byte[] der = Base64.getDecoder().decode(clean);
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            X509Certificate cert = (X509Certificate) cf.generateCertificate(new ByteArrayInputStream(der));
            cert.checkValidity();
            return cert;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired X.509 certificate: " + ex.getMessage());
        }
    }

    private boolean lookupTxtRecord(String host, String expectedToken) {
        try {
            Hashtable<String, String> env = new Hashtable<>();
            env.put("java.naming.factory.initial", "com.sun.jndi.dns.DnsContextFactory");
            env.put("com.sun.jndi.dns.timeout.initial", "2000");
            env.put("com.sun.jndi.dns.timeout.retries", "1");
            InitialDirContext dirContext = new InitialDirContext(env);
            Attributes attrs = dirContext.getAttributes(host, new String[]{"TXT"});
            Attribute txt = attrs.get("TXT");
            if (txt == null) return false;
            for (int i = 0; i < txt.size(); i++) {
                String val = String.valueOf(txt.get(i)).replace("\"", "");
                if (val.contains(expectedToken)) {
                    return true;
                }
            }
            return false;
        } catch (Exception ex) {
            return false;
        }
    }

    private boolean probeHttpsTls(String host) {
        try (SSLSocket socket = (SSLSocket) SSLSocketFactory.getDefault().createSocket()) {
            socket.connect(new java.net.InetSocketAddress(host, 443), 2000);
            socket.setSoTimeout(2000);
            socket.startHandshake();
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private String trimOrNull(String v) {
        return (v != null && !v.isBlank()) ? v.trim() : null;
    }

    private SsoViewDto toSsoDto(SsoConfiguration c) {
        return new SsoViewDto(
                c.getId(), c.getOrganizationId(), c.getProviderType(), c.getDisplayName(),
                c.getIssuerUri(), c.getAuthorizationEndpoint(), c.getTokenEndpoint(), c.getJwksUri(),
                c.getSsoLoginUrl(), c.getEntityId(), c.getClientId(),
                c.getEncryptedClientSecret() != null && !c.getEncryptedClientSecret().isBlank(),
                c.getX509CertificatePem() != null && !c.getX509CertificatePem().isBlank(),
                c.getVerifiedDomain(), c.isDomainVerified(), c.isEnforceSso(), c.isAllowPasswordFallback(),
                c.getAttributeMappingJson(), c.getRoleMappingJson(), c.getStatus(),
                c.getVerifiedAt(), c.getLastError(), c.getUpdatedAt()
        );
    }
}
