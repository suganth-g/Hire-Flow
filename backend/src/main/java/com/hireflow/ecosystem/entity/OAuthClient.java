package com.hireflow.ecosystem.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "oauth_clients")
public class OAuthClient extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "developer_app_id", nullable = false)
    private Long developerAppId;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "client_id", nullable = false, unique = true, length = 120)
    private String clientId;

    @Column(name = "client_secret_hash", nullable = false, length = 255)
    private String clientSecretHash;

    @Column(name = "client_secret_prefix", nullable = false, length = 20)
    private String clientSecretPrefix;

    @Column(name = "client_name", nullable = false, length = 150)
    private String clientName;

    @Column(name = "redirect_uris", nullable = false, length = 1000)
    private String redirectUris;

    @Column(name = "allowed_scopes", nullable = false, length = 500)
    private String allowedScopes = "jobs:read,candidates:read";

    @Column(name = "grant_types", nullable = false, length = 200)
    private String grantTypes = "authorization_code,refresh_token";

    @Column(name = "pkce_required", nullable = false)
    private boolean pkceRequired = true;

    @Column(name = "access_token_ttl_seconds", nullable = false)
    private int accessTokenTtlSeconds = 900;

    @Column(name = "refresh_token_ttl_seconds", nullable = false)
    private int refreshTokenTtlSeconds = 604800;

    @Column(nullable = false, length = 30)
    private String status = "ACTIVE";

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getDeveloperAppId() { return developerAppId; }
    public void setDeveloperAppId(Long developerAppId) { this.developerAppId = developerAppId; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public String getClientId() { return clientId; }
    public void setClientId(String clientId) { this.clientId = clientId; }
    public String getClientSecretHash() { return clientSecretHash; }
    public void setClientSecretHash(String clientSecretHash) { this.clientSecretHash = clientSecretHash; }
    public String getClientSecretPrefix() { return clientSecretPrefix; }
    public void setClientSecretPrefix(String clientSecretPrefix) { this.clientSecretPrefix = clientSecretPrefix; }
    public String getClientName() { return clientName; }
    public void setClientName(String clientName) { this.clientName = clientName; }
    public String getRedirectUris() { return redirectUris; }
    public void setRedirectUris(String redirectUris) { this.redirectUris = redirectUris; }
    public String getAllowedScopes() { return allowedScopes; }
    public void setAllowedScopes(String allowedScopes) { this.allowedScopes = allowedScopes; }
    public String getGrantTypes() { return grantTypes; }
    public void setGrantTypes(String grantTypes) { this.grantTypes = grantTypes; }
    public boolean isPkceRequired() { return pkceRequired; }
    public void setPkceRequired(boolean pkceRequired) { this.pkceRequired = pkceRequired; }
    public int getAccessTokenTtlSeconds() { return accessTokenTtlSeconds; }
    public void setAccessTokenTtlSeconds(int accessTokenTtlSeconds) { this.accessTokenTtlSeconds = accessTokenTtlSeconds; }
    public int getRefreshTokenTtlSeconds() { return refreshTokenTtlSeconds; }
    public void setRefreshTokenTtlSeconds(int refreshTokenTtlSeconds) { this.refreshTokenTtlSeconds = refreshTokenTtlSeconds; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
