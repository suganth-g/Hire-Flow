package com.hireflow.ecosystem.controller;

import com.hireflow.ai.service.WorkflowAutomationService.ExecutionDto;
import com.hireflow.common.dto.ApiResponse;
import com.hireflow.ecosystem.entity.*;
import com.hireflow.ecosystem.service.*;
import com.hireflow.ecosystem.service.MarketplaceAndAutomationService.CatalogWithInstallDto;
import com.hireflow.ecosystem.service.PartnerAndAdminService.EcosystemAnalyticsDto;
import com.hireflow.ecosystem.service.PartnerAndAdminService.PartnerSummaryDto;
import com.hireflow.ecosystem.service.WhiteLabelAndSsoService.PublicBrandingDto;
import com.hireflow.ecosystem.service.WhiteLabelAndSsoService.SsoViewDto;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Integration Marketplace, Workflow Integration Triggers, White-Label SaaS & Custom Domains,
 * Enterprise SSO, Partner Ecosystem, and Marketplace Administration Controller.
 */
@RestController
public class EcosystemPlatformController {

    private final MarketplaceAndAutomationService marketplaceService;
    private final WhiteLabelAndSsoService whiteLabelSsoService;
    private final PartnerAndAdminService partnerAdminService;

    public EcosystemPlatformController(
            MarketplaceAndAutomationService marketplaceService,
            WhiteLabelAndSsoService whiteLabelSsoService,
            PartnerAndAdminService partnerAdminService) {
        this.marketplaceService = marketplaceService;
        this.whiteLabelSsoService = whiteLabelSsoService;
        this.partnerAdminService = partnerAdminService;
    }

    // ---------------------------------------------------------------------
    // Integration Marketplace & Workflow Integration Triggers
    // ---------------------------------------------------------------------
    @GetMapping({"/api/marketplace/integrations", "/api/v1/marketplace/integrations"})
    public ResponseEntity<ApiResponse<List<CatalogWithInstallDto>>> listMarketplace(
            Authentication auth,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) String category) {
        return ResponseEntity.ok(ApiResponse.ok(marketplaceService.listCatalogForOrg(auth.getName(), organizationId, category)));
    }

    @PostMapping({"/api/marketplace/installations", "/api/v1/marketplace/installations"})
    public ResponseEntity<ApiResponse<CatalogWithInstallDto>> installIntegration(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        return ResponseEntity.ok(ApiResponse.ok("Integration configuration saved",
                marketplaceService.configureAndInstall(
                        auth.getName(), orgId,
                        String.valueOf(body.get("integrationKey")),
                        (String) body.get("endpointUrl"),
                        (String) body.get("credentialToken"),
                        (String) body.get("configSummary"),
                        Boolean.TRUE.equals(body.get("verifyNow"))
                )));
    }

    @DeleteMapping({"/api/marketplace/installations/{integrationKey}", "/api/v1/marketplace/installations/{integrationKey}"})
    public ResponseEntity<ApiResponse<CatalogWithInstallDto>> disconnectIntegration(
            Authentication auth,
            @PathVariable String integrationKey,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Integration disconnected",
                marketplaceService.disconnect(auth.getName(), organizationId, integrationKey)));
    }

    @PostMapping({"/api/marketplace/workflows/trigger", "/api/v1/marketplace/workflows/trigger"})
    public ResponseEntity<ApiResponse<ExecutionDto>> triggerIntegrationWorkflow(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        return ResponseEntity.ok(ApiResponse.ok("Integration workflow processed",
                marketplaceService.triggerIntegrationWorkflow(
                        auth.getName(), orgId,
                        String.valueOf(body.get("integrationKey")),
                        String.valueOf(body.get("eventType")),
                        (String) body.get("idempotencyKey"),
                        (String) body.get("payloadSummary")
                )));
    }

    // ---------------------------------------------------------------------
    // White-Label Customization & Custom Domains
    // ---------------------------------------------------------------------
    @GetMapping({"/api/enterprise/branding/public", "/api/v1/enterprise/branding/public"})
    public ResponseEntity<ApiResponse<PublicBrandingDto>> publicBranding(
            @RequestParam(required = false) String orgSlug,
            @RequestParam(required = false) String domain) {
        return ResponseEntity.ok(ApiResponse.ok(whiteLabelSsoService.getPublicBranding(orgSlug, domain)));
    }

    @GetMapping({"/api/enterprise/branding", "/api/v1/enterprise/branding"})
    public ResponseEntity<ApiResponse<List<WhiteLabelConfiguration>>> listBranding(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok(whiteLabelSsoService.listBrandingVersions(auth.getName(), organizationId)));
    }

    @PostMapping({"/api/enterprise/branding", "/api/v1/enterprise/branding"})
    public ResponseEntity<ApiResponse<WhiteLabelConfiguration>> saveBrandingDraft(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Branding draft saved",
                whiteLabelSsoService.saveBrandingDraft(
                        auth.getName(), orgId,
                        (String) body.get("brandName"),
                        (String) body.get("logoUrl"),
                        (String) body.get("faviconUrl"),
                        (String) body.get("primaryColor"),
                        (String) body.get("secondaryColor"),
                        (String) body.get("surfaceColor"),
                        (String) body.get("textColor"),
                        (String) body.get("loginHeadline"),
                        (String) body.get("loginSubheadline"),
                        (String) body.get("candidatePortalTitle"),
                        (String) body.get("emailHeaderText"),
                        (String) body.get("reportFooterText"),
                        (String) body.get("footerText")
                )));
    }

    @PostMapping({"/api/enterprise/branding/{id}/publish", "/api/v1/enterprise/branding/{id}/publish"})
    public ResponseEntity<ApiResponse<WhiteLabelConfiguration>> publishBranding(
            Authentication auth,
            @PathVariable Long id,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("White-label branding published",
                whiteLabelSsoService.publishBranding(auth.getName(), organizationId, id)));
    }

    @PostMapping({"/api/enterprise/branding/{id}/rollback", "/api/v1/enterprise/branding/{id}/rollback"})
    public ResponseEntity<ApiResponse<WhiteLabelConfiguration>> rollbackBranding(
            Authentication auth,
            @PathVariable Long id,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Rolled back to selected branding version",
                whiteLabelSsoService.rollbackBranding(auth.getName(), organizationId, id)));
    }

    @GetMapping({"/api/enterprise/domains", "/api/v1/enterprise/domains"})
    public ResponseEntity<ApiResponse<List<CustomDomain>>> listDomains(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok(whiteLabelSsoService.listDomains(auth.getName(), organizationId)));
    }

    @PostMapping({"/api/enterprise/domains", "/api/v1/enterprise/domains"})
    public ResponseEntity<ApiResponse<CustomDomain>> registerDomain(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Custom domain registered (DNS TXT pending)",
                whiteLabelSsoService.registerCustomDomain(auth.getName(), orgId, (String) body.get("domainName"))));
    }

    @PostMapping({"/api/enterprise/domains/{id}/verify", "/api/v1/enterprise/domains/{id}/verify"})
    public ResponseEntity<ApiResponse<CustomDomain>> verifyDomain(
            Authentication auth, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Domain verification check completed",
                whiteLabelSsoService.verifyCustomDomain(auth.getName(), id)));
    }

    @PostMapping({"/api/enterprise/domains/{id}/suspend", "/api/v1/enterprise/domains/{id}/suspend"})
    public ResponseEntity<ApiResponse<CustomDomain>> suspendDomain(
            Authentication auth, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Domain suspended",
                whiteLabelSsoService.suspendDomain(auth.getName(), id)));
    }

    // ---------------------------------------------------------------------
    // Enterprise SSO
    // ---------------------------------------------------------------------
    @GetMapping({"/api/enterprise/sso", "/api/v1/enterprise/sso"})
    public ResponseEntity<ApiResponse<SsoViewDto>> getSso(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok(whiteLabelSsoService.getSsoConfig(auth.getName(), organizationId)));
    }

    @PutMapping({"/api/enterprise/sso", "/api/v1/enterprise/sso"})
    public ResponseEntity<ApiResponse<SsoViewDto>> saveSso(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        Long orgId = body.get("organizationId") instanceof Number n ? n.longValue() : null;
        return ResponseEntity.ok(ApiResponse.ok("SSO configuration saved",
                whiteLabelSsoService.saveSsoConfig(
                        auth.getName(), orgId,
                        (String) body.get("providerType"),
                        (String) body.get("displayName"),
                        (String) body.get("issuerUri"),
                        (String) body.get("authorizationEndpoint"),
                        (String) body.get("tokenEndpoint"),
                        (String) body.get("jwksUri"),
                        (String) body.get("ssoLoginUrl"),
                        (String) body.get("entityId"),
                        (String) body.get("clientId"),
                        (String) body.get("clientSecret"),
                        (String) body.get("x509CertificatePem"),
                        (String) body.get("verifiedDomain"),
                        Boolean.TRUE.equals(body.get("enforceSso")),
                        !Boolean.FALSE.equals(body.get("allowPasswordFallback")),
                        (String) body.get("attributeMappingJson"),
                        (String) body.get("roleMappingJson")
                )));
    }

    @PostMapping({"/api/enterprise/sso/verify", "/api/v1/enterprise/sso/verify", "/api/enterprise/sso/test", "/api/v1/enterprise/sso/test"})
    public ResponseEntity<ApiResponse<SsoViewDto>> verifySso(
            Authentication auth,
            @RequestBody(required = false) Map<String, Object> body) {
        Long orgId = body != null && body.get("organizationId") instanceof Number n ? n.longValue() : null;
        boolean activate = body != null && Boolean.TRUE.equals(body.get("activate"));
        return ResponseEntity.ok(ApiResponse.ok("SSO configuration verified",
                whiteLabelSsoService.verifySsoConfiguration(auth.getName(), orgId, activate)));
    }

    // ---------------------------------------------------------------------
    // Partner Ecosystem (Separate Partner Authorization)
    // ---------------------------------------------------------------------
    @GetMapping({"/api/partners", "/api/v1/partners"})
    public ResponseEntity<ApiResponse<List<PartnerSummaryDto>>> listPartners(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(partnerAdminService.listMyPartners(auth.getName())));
    }

    @PostMapping({"/api/partners", "/api/v1/partners"})
    public ResponseEntity<ApiResponse<PartnerSummaryDto>> registerPartner(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Partner organization registered",
                partnerAdminService.registerPartner(
                        auth.getName(),
                        (String) body.get("name"),
                        (String) body.get("website"),
                        (String) body.get("contactEmail"),
                        (String) body.get("description")
                )));
    }

    @PostMapping({"/api/partners/applications", "/api/v1/partners/applications"})
    public ResponseEntity<ApiResponse<PartnerApplication>> submitPartnerApp(
            Authentication auth,
            @RequestBody Map<String, Object> body) {
        Long partnerOrgId = body.get("partnerOrgId") instanceof Number n ? n.longValue() : null;
        Long devAppId = body.get("developerAppId") instanceof Number n ? n.longValue() : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Partner integration submitted for review",
                partnerAdminService.submitPartnerIntegration(
                        auth.getName(), partnerOrgId, devAppId,
                        (String) body.get("title"),
                        (String) body.get("category"),
                        (String) body.get("submissionNotes")
                )));
    }

    // ---------------------------------------------------------------------
    // Marketplace & Ecosystem Administration (ADMIN Role Required)
    // ---------------------------------------------------------------------
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping({"/api/admin/marketplace", "/api/v1/admin/marketplace"})
    public ResponseEntity<ApiResponse<Map<String, Object>>> marketplaceAdminDashboard() {
        return ResponseEntity.ok(ApiResponse.ok(partnerAdminService.getAdminDashboard()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping({"/api/admin/developers/applications/{id}/review", "/api/v1/admin/developers/applications/{id}/review"})
    public ResponseEntity<ApiResponse<DeveloperApplication>> reviewDevApp(
            Authentication auth, @PathVariable Long id, @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.ok("Application status updated",
                partnerAdminService.reviewDeveloperApp(auth.getName(), id, body.get("status"), body.get("notes"))));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping({"/api/admin/partners/{id}/verify", "/api/v1/admin/partners/{id}/verify"})
    public ResponseEntity<ApiResponse<PartnerOrganization>> verifyPartner(
            Authentication auth, @PathVariable Long id, @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.ok("Partner status updated",
                partnerAdminService.verifyPartner(auth.getName(), id, body.get("verificationStatus"), body.get("partnerTier"))));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping({"/api/admin/partners/applications/{id}/review", "/api/v1/admin/partners/applications/{id}/review"})
    public ResponseEntity<ApiResponse<PartnerApplication>> reviewPartnerApp(
            Authentication auth, @PathVariable Long id, @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.ok("Partner submission updated",
                partnerAdminService.reviewPartnerSubmission(auth.getName(), id, body.get("status"), body.get("notes"))));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping({"/api/admin/integrations/{id}/visibility", "/api/v1/admin/integrations/{id}/visibility"})
    public ResponseEntity<ApiResponse<IntegrationCatalogItem>> toggleIntegrationVisibility(
            Authentication auth, @PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(ApiResponse.ok("Integration catalog updated",
                partnerAdminService.toggleCatalogPublished(auth.getName(), id, Boolean.TRUE.equals(body.get("published")))));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping({"/api/admin/ecosystem-analytics", "/api/v1/admin/ecosystem-analytics"})
    public ResponseEntity<ApiResponse<EcosystemAnalyticsDto>> ecosystemAnalytics(
            @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok(partnerAdminService.getEcosystemAnalytics(organizationId)));
    }
}
