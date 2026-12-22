package com.hireflow.ecosystem.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "sso_configurations")
public class SsoConfiguration extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false, unique = true)
    private Long organizationId;

    @Column(name = "provider_type", nullable = false, length = 40)
    private String providerType = "OIDC";

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(name = "issuer_uri", length = 500)
    private String issuerUri;

    @Column(name = "authorization_endpoint", length = 500)
    private String authorizationEndpoint;

    @Column(name = "token_endpoint", length = 500)
    private String tokenEndpoint;

    @Column(name = "jwks_uri", length = 500)
    private String jwksUri;

    @Column(name = "sso_login_url", length = 500)
    private String ssoLoginUrl;

    @Column(name = "entity_id", length = 255)
    private String entityId;

    @Column(name = "client_id", length = 255)
    private String clientId;

    @Column(name = "encrypted_client_secret", columnDefinition = "TEXT")
    private String encryptedClientSecret;

    @Column(name = "x509_certificate_pem", columnDefinition = "TEXT")
    private String x509CertificatePem;

    @Column(name = "verified_domain", length = 255)
    private String verifiedDomain;

    @Column(name = "domain_verified", nullable = false)
    private boolean domainVerified = false;

    @Column(name = "enforce_sso", nullable = false)
    private boolean enforceSso = false;

    @Column(name = "allow_password_fallback", nullable = false)
    private boolean allowPasswordFallback = true;

    @Column(name = "attribute_mapping_json", columnDefinition = "TEXT")
    private String attributeMappingJson;

    @Column(name = "role_mapping_json", columnDefinition = "TEXT")
    private String roleMappingJson;

    @Column(nullable = false, length = 30)
    private String status = "DRAFT";

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "last_error", length = 500)
    private String lastError;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public String getProviderType() { return providerType; }
    public void setProviderType(String providerType) { this.providerType = providerType; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getIssuerUri() { return issuerUri; }
    public void setIssuerUri(String issuerUri) { this.issuerUri = issuerUri; }
    public String getAuthorizationEndpoint() { return authorizationEndpoint; }
    public void setAuthorizationEndpoint(String authorizationEndpoint) { this.authorizationEndpoint = authorizationEndpoint; }
    public String getTokenEndpoint() { return tokenEndpoint; }
    public void setTokenEndpoint(String tokenEndpoint) { this.tokenEndpoint = tokenEndpoint; }
    public String getJwksUri() { return jwksUri; }
    public void setJwksUri(String jwksUri) { this.jwksUri = jwksUri; }
    public String getSsoLoginUrl() { return ssoLoginUrl; }
    public void setSsoLoginUrl(String ssoLoginUrl) { this.ssoLoginUrl = ssoLoginUrl; }
    public String getEntityId() { return entityId; }
    public void setEntityId(String entityId) { this.entityId = entityId; }
    public String getClientId() { return clientId; }
    public void setClientId(String clientId) { this.clientId = clientId; }
    public String getEncryptedClientSecret() { return encryptedClientSecret; }
    public void setEncryptedClientSecret(String encryptedClientSecret) { this.encryptedClientSecret = encryptedClientSecret; }
    public String getX509CertificatePem() { return x509CertificatePem; }
    public void setX509CertificatePem(String x509CertificatePem) { this.x509CertificatePem = x509CertificatePem; }
    public String getVerifiedDomain() { return verifiedDomain; }
    public void setVerifiedDomain(String verifiedDomain) { this.verifiedDomain = verifiedDomain; }
    public boolean isDomainVerified() { return domainVerified; }
    public void setDomainVerified(boolean domainVerified) { this.domainVerified = domainVerified; }
    public boolean isEnforceSso() { return enforceSso; }
    public void setEnforceSso(boolean enforceSso) { this.enforceSso = enforceSso; }
    public boolean isAllowPasswordFallback() { return allowPasswordFallback; }
    public void setAllowPasswordFallback(boolean allowPasswordFallback) { this.allowPasswordFallback = allowPasswordFallback; }
    public String getAttributeMappingJson() { return attributeMappingJson; }
    public void setAttributeMappingJson(String attributeMappingJson) { this.attributeMappingJson = attributeMappingJson; }
    public String getRoleMappingJson() { return roleMappingJson; }
    public void setRoleMappingJson(String roleMappingJson) { this.roleMappingJson = roleMappingJson; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(Instant verifiedAt) { this.verifiedAt = verifiedAt; }
    public String getLastError() { return lastError; }
    public void setLastError(String lastError) { this.lastError = lastError; }
}
