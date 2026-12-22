package com.hireflow.ecosystem.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "integration_catalog_items")
public class IntegrationCatalogItem extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "integration_key", nullable = false, unique = true, length = 80)
    private String integrationKey;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 60)
    private String category;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "logo_url", length = 500)
    private String logoUrl;

    @Column(name = "supported_features", nullable = false, length = 500)
    private String supportedFeatures;

    @Column(name = "required_scopes", nullable = false, length = 500)
    private String requiredScopes;

    @Column(name = "auth_type", nullable = false, length = 40)
    private String authType = "OAUTH2";

    @Column(name = "setup_instructions", nullable = false, columnDefinition = "TEXT")
    private String setupInstructions;

    @Column(name = "provider_status", nullable = false, length = 40)
    private String providerStatus = "BYO_CREDENTIALS";

    @Column(name = "partner_org_id")
    private Long partnerOrgId;

    @Column(nullable = false, length = 30)
    private String version = "1.0.0";

    @Column(nullable = false)
    private boolean published = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getIntegrationKey() { return integrationKey; }
    public void setIntegrationKey(String integrationKey) { this.integrationKey = integrationKey; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getLogoUrl() { return logoUrl; }
    public void setLogoUrl(String logoUrl) { this.logoUrl = logoUrl; }
    public String getSupportedFeatures() { return supportedFeatures; }
    public void setSupportedFeatures(String supportedFeatures) { this.supportedFeatures = supportedFeatures; }
    public String getRequiredScopes() { return requiredScopes; }
    public void setRequiredScopes(String requiredScopes) { this.requiredScopes = requiredScopes; }
    public String getAuthType() { return authType; }
    public void setAuthType(String authType) { this.authType = authType; }
    public String getSetupInstructions() { return setupInstructions; }
    public void setSetupInstructions(String setupInstructions) { this.setupInstructions = setupInstructions; }
    public String getProviderStatus() { return providerStatus; }
    public void setProviderStatus(String providerStatus) { this.providerStatus = providerStatus; }
    public Long getPartnerOrgId() { return partnerOrgId; }
    public void setPartnerOrgId(Long partnerOrgId) { this.partnerOrgId = partnerOrgId; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public boolean isPublished() { return published; }
    public void setPublished(boolean published) { this.published = published; }
}
