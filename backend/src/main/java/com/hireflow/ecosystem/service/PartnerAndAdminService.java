package com.hireflow.ecosystem.service;

import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.ecosystem.entity.*;
import com.hireflow.ecosystem.repository.*;
import com.hireflow.enterprise.service.TenantAccessService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

/**
 * Partner Ecosystem Management (strictly separated from customer tenant roles)
 * and Platform Marketplace Administration + Ecosystem Analytics.
 */
@Service
public class PartnerAndAdminService {

    private static final Set<String> PARTNER_ROLES = Set.of("PARTNER_OWNER", "PARTNER_DEVELOPER", "PARTNER_ADMIN");

    public record PartnerSummaryDto(
            PartnerOrganization partner,
            String memberRole,
            List<PartnerApplication> applications
    ) {}

    public record EcosystemAnalyticsDto(
            long totalDeveloperApps,
            long approvedApps,
            long totalPartners,
            long verifiedPartners,
            long catalogIntegrations,
            long activeInstallations,
            long totalApiRequests,
            long apiErrorRequests,
            double apiErrorRatePercent,
            long totalWebhookDeliveries,
            long deliveredWebhooks,
            long failedOrDeadLetterWebhooks,
            long publishedWhiteLabels,
            long activeCustomDomains,
            long activeSsoConfigs
    ) {}

    private final PartnerOrganizationRepository partnerRepo;
    private final PartnerMembershipRepository memberRepo;
    private final PartnerApplicationRepository partnerAppRepo;
    private final DeveloperApplicationRepository devAppRepo;
    private final OAuthClientRepository oauthClientRepo;
    private final IntegrationCatalogItemRepository catalogRepo;
    private final IntegrationInstallationRepository installRepo;
    private final ApiUsageRecordRepository usageRepo;
    private final WebhookDeliveryRepository deliveryRepo;
    private final WhiteLabelConfigurationRepository whiteLabelRepo;
    private final CustomDomainRepository domainRepo;
    private final SsoConfigurationRepository ssoRepo;
    private final IntegrationAuditEventRepository auditRepo;
    private final TenantAccessService tenantAccess;
    private final EcosystemSecurityService security;

    public PartnerAndAdminService(
            PartnerOrganizationRepository partnerRepo,
            PartnerMembershipRepository memberRepo,
            PartnerApplicationRepository partnerAppRepo,
            DeveloperApplicationRepository devAppRepo,
            OAuthClientRepository oauthClientRepo,
            IntegrationCatalogItemRepository catalogRepo,
            IntegrationInstallationRepository installRepo,
            ApiUsageRecordRepository usageRepo,
            WebhookDeliveryRepository deliveryRepo,
            WhiteLabelConfigurationRepository whiteLabelRepo,
            CustomDomainRepository domainRepo,
            SsoConfigurationRepository ssoRepo,
            IntegrationAuditEventRepository auditRepo,
            TenantAccessService tenantAccess,
            EcosystemSecurityService security) {
        this.partnerRepo = partnerRepo;
        this.memberRepo = memberRepo;
        this.partnerAppRepo = partnerAppRepo;
        this.devAppRepo = devAppRepo;
        this.oauthClientRepo = oauthClientRepo;
        this.catalogRepo = catalogRepo;
        this.installRepo = installRepo;
        this.usageRepo = usageRepo;
        this.deliveryRepo = deliveryRepo;
        this.whiteLabelRepo = whiteLabelRepo;
        this.domainRepo = domainRepo;
        this.ssoRepo = ssoRepo;
        this.auditRepo = auditRepo;
        this.tenantAccess = tenantAccess;
        this.security = security;
    }

    // ---------------------------------------------------------------------
    // Partner Portal (Separate Role & Authorization Boundary)
    // ---------------------------------------------------------------------
    @Transactional
    public PartnerSummaryDto registerPartner(
            String actorEmail, String name, String website, String contactEmail, String description) {
        User user = tenantAccess.getUser(actorEmail);
        if (name == null || name.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Partner organization name is required");
        }
        List<PartnerMembership> existing = memberRepo.findByUserIdAndStatus(user.getId(), "ACTIVE");
        if (!existing.isEmpty()) {
            PartnerMembership pm = existing.get(0);
            PartnerOrganization po = partnerRepo.findById(pm.getPartnerOrgId())
                    .orElseThrow(() -> new ResourceNotFoundException("Partner organization not found"));
            return new PartnerSummaryDto(po, pm.getRole(), partnerAppRepo.findByPartnerOrgIdOrderByCreatedAtDesc(po.getId()));
        }

        String baseSlug = name.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (baseSlug.isBlank()) baseSlug = "partner";
        String slug = baseSlug + "-" + UUID.randomUUID().toString().substring(0, 6);

        PartnerOrganization org = new PartnerOrganization();
        org.setName(name.trim());
        org.setSlug(slug);
        org.setWebsite(security.validateSafeAssetUrl(website));
        org.setContactEmail(contactEmail != null && !contactEmail.isBlank() ? contactEmail.trim() : user.getEmail());
        org.setDescription(description != null ? description.trim() : "");
        org.setVerificationStatus("PENDING");
        org = partnerRepo.save(org);

        PartnerMembership pm = new PartnerMembership();
        pm.setPartnerOrgId(org.getId());
        pm.setUserId(user.getId());
        pm.setRole("PARTNER_OWNER");
        pm.setStatus("ACTIVE");
        memberRepo.save(pm);

        security.recordAudit(null, actorEmail, "PARTNER", "PARTNER_REGISTERED",
                "PARTNER_ORG", String.valueOf(org.getId()), "INFO", "Registered partner organization '" + org.getName() + "'");
        return new PartnerSummaryDto(org, pm.getRole(), List.of());
    }

    @Transactional(readOnly = true)
    public List<PartnerSummaryDto> listMyPartners(String actorEmail) {
        User user = tenantAccess.getUser(actorEmail);
        List<PartnerSummaryDto> out = new ArrayList<>();
        for (PartnerMembership pm : memberRepo.findByUserIdAndStatus(user.getId(), "ACTIVE")) {
            partnerRepo.findById(pm.getPartnerOrgId()).ifPresent(po ->
                    out.add(new PartnerSummaryDto(po, pm.getRole(), partnerAppRepo.findByPartnerOrgIdOrderByCreatedAtDesc(po.getId())))
            );
        }
        return out;
    }

    @Transactional
    public PartnerApplication submitPartnerIntegration(
            String actorEmail, Long partnerOrgId, Long developerAppId,
            String title, String category, String submissionNotes) {
        User user = tenantAccess.getUser(actorEmail);
        PartnerMembership pm = memberRepo.findByPartnerOrgIdAndUserId(partnerOrgId, user.getId())
                .filter(m -> "ACTIVE".equals(m.getStatus()) && PARTNER_ROLES.contains(m.getRole()))
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Partner membership role required"));

        PartnerOrganization partner = partnerRepo.findById(partnerOrgId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner organization not found"));
        if ("SUSPENDED".equals(partner.getVerificationStatus())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Suspended partner cannot submit integrations");
        }
        if (title == null || title.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Integration title is required");
        }

        PartnerApplication pa = new PartnerApplication();
        pa.setPartnerOrgId(partnerOrgId);
        pa.setDeveloperAppId(developerAppId);
        pa.setTitle(title.trim());
        pa.setCategory(category != null && !category.isBlank() ? category.trim().toUpperCase(Locale.ROOT) : "DEVELOPER_TOOLS");
        pa.setSubmissionNotes(submissionNotes);
        pa.setReviewStatus("SUBMITTED");
        pa = partnerAppRepo.save(pa);

        security.recordAudit(null, actorEmail, "PARTNER", "PARTNER_INTEGRATION_SUBMITTED",
                "PARTNER_APP", String.valueOf(pa.getId()), "INFO",
                "Partner '" + partner.getName() + "' (" + pm.getRole() + ") submitted '" + pa.getTitle() + "'");
        return pa;
    }

    // ---------------------------------------------------------------------
    // Marketplace Administration (Platform ADMIN Only)
    // ---------------------------------------------------------------------
    @Transactional(readOnly = true)
    public Map<String, Object> getAdminDashboard() {
        return Map.of(
                "analytics", getEcosystemAnalytics(null),
                "developerApplications", devAppRepo.findAllByOrderByCreatedAtDesc(),
                "partnerOrganizations", partnerRepo.findAllByOrderByCreatedAtDesc(),
                "partnerApplications", partnerAppRepo.findAllByOrderByCreatedAtDesc(),
                "catalog", catalogRepo.findAllByOrderByCategoryAscNameAsc(),
                "recentApiUsage", usageRepo.findTop100ByOrderByCreatedAtDesc(),
                "recentWebhookDeliveries", deliveryRepo.findTop100ByOrderByCreatedAtDesc(),
                "securityEvents", auditRepo.findTop100ByOrderByCreatedAtDesc()
        );
    }

    @Transactional
    public DeveloperApplication reviewDeveloperApp(String adminEmail, Long appId, String status, String notes) {
        DeveloperApplication app = devAppRepo.findById(appId)
                .orElseThrow(() -> new ResourceNotFoundException("Developer application not found"));
        String target = status != null ? status.trim().toUpperCase(Locale.ROOT) : "";
        if (!Set.of("APPROVED", "REJECTED", "SUSPENDED", "ARCHIVED").contains(target)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid review status: " + target);
        }
        app.setStatus(target);
        app.setReviewNotes(notes);
        app.setReviewedByEmail(adminEmail);
        app.setReviewedAt(Instant.now());
        app = devAppRepo.save(app);

        if ("SUSPENDED".equals(target)) {
            for (OAuthClient c : oauthClientRepo.findByDeveloperAppIdOrderByCreatedAtDesc(appId)) {
                c.setStatus("SUSPENDED");
                oauthClientRepo.save(c);
            }
        }
        security.recordAudit(app.getOrganizationId(), adminEmail, "ADMIN", "DEV_APP_" + target,
                "DEVELOPER_APP", String.valueOf(appId), "SUSPENDED".equals(target) ? "WARN" : "INFO",
                "Admin set app status=" + target);
        return app;
    }

    @Transactional
    public PartnerOrganization verifyPartner(String adminEmail, Long partnerId, String verificationStatus, String tier) {
        PartnerOrganization po = partnerRepo.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner organization not found"));
        String nextStatus = verificationStatus != null ? verificationStatus.trim().toUpperCase(Locale.ROOT) : "VERIFIED";
        if (!Set.of("PENDING", "VERIFIED", "SUSPENDED").contains(nextStatus)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid partner verification status");
        }
        po.setVerificationStatus(nextStatus);
        if (tier != null && Set.of("STANDARD", "TECHNOLOGY", "STRATEGIC").contains(tier.trim().toUpperCase(Locale.ROOT))) {
            po.setPartnerTier(tier.trim().toUpperCase(Locale.ROOT));
        }
        po = partnerRepo.save(po);
        security.recordAudit(null, adminEmail, "ADMIN", "PARTNER_" + nextStatus,
                "PARTNER_ORG", String.valueOf(partnerId), "INFO", "Updated partner status=" + nextStatus);
        return po;
    }

    @Transactional
    public PartnerApplication reviewPartnerSubmission(String adminEmail, Long submissionId, String status, String notes) {
        PartnerApplication pa = partnerAppRepo.findById(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner submission not found"));
        String next = status != null ? status.trim().toUpperCase(Locale.ROOT) : "";
        if (!Set.of("IN_REVIEW", "APPROVED", "REJECTED", "SUSPENDED").contains(next)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid partner review status: " + next);
        }
        pa.setReviewStatus(next);
        pa.setReviewerEmail(adminEmail);
        pa.setReviewNotes(notes);
        pa.setReviewedAt(Instant.now());

        if ("APPROVED".equals(next) && pa.getCatalogItemId() == null) {
            IntegrationCatalogItem item = new IntegrationCatalogItem();
            item.setIntegrationKey("partner-" + pa.getPartnerOrgId() + "-" + pa.getId());
            item.setName(pa.getTitle());
            item.setCategory(pa.getCategory());
            item.setDescription(pa.getSubmissionNotes() != null && !pa.getSubmissionNotes().isBlank()
                    ? pa.getSubmissionNotes() : "Verified Partner Integration");
            item.setSupportedFeatures("Webhook Events,API Sync");
            item.setRequiredScopes("jobs:read,candidates:read");
            item.setAuthType("OAUTH2");
            item.setSetupInstructions("Install and provide authorized partner OAuth credentials.");
            item.setProviderStatus("BYO_CREDENTIALS");
            item.setPartnerOrgId(pa.getPartnerOrgId());
            item.setPublished(true);
            item = catalogRepo.save(item);
            pa.setCatalogItemId(item.getId());
        }
        pa = partnerAppRepo.save(pa);
        security.recordAudit(null, adminEmail, "ADMIN", "PARTNER_APP_" + next,
                "PARTNER_APP", String.valueOf(submissionId), "INFO", "Partner submission status=" + next);
        return pa;
    }

    @Transactional
    public IntegrationCatalogItem toggleCatalogPublished(String adminEmail, Long catalogId, boolean published) {
        IntegrationCatalogItem item = catalogRepo.findById(catalogId)
                .orElseThrow(() -> new ResourceNotFoundException("Catalog item not found"));
        item.setPublished(published);
        item = catalogRepo.save(item);
        security.recordAudit(null, adminEmail, "ADMIN", "CATALOG_VISIBILITY_CHANGED",
                "INTEGRATION", item.getIntegrationKey(), "WARN", "published=" + published);
        return item;
    }

    @Transactional(readOnly = true)
    public EcosystemAnalyticsDto getEcosystemAnalytics(Long scopedOrgId) {
        long totalApps = scopedOrgId != null ? devAppRepo.findByOrganizationIdOrderByCreatedAtDesc(scopedOrgId).size() : devAppRepo.count();
        long approvedApps = (scopedOrgId != null ? devAppRepo.findByOrganizationIdOrderByCreatedAtDesc(scopedOrgId) : devAppRepo.findAll())
                .stream().filter(a -> "APPROVED".equals(a.getStatus())).count();
        long partners = partnerRepo.count();
        long verifiedPartners = partnerRepo.findAll().stream().filter(p -> "VERIFIED".equals(p.getVerificationStatus())).count();
        long catalogCount = catalogRepo.findByPublishedTrueOrderByCategoryAscNameAsc().size();
        long installs = (scopedOrgId != null ? installRepo.findByOrganizationIdOrderByCreatedAtDesc(scopedOrgId) : installRepo.findAll())
                .stream().filter(i -> !"DISCONNECTED".equals(i.getStatus())).count();

        long apiTotal = scopedOrgId != null ? usageRepo.countByOrganizationId(scopedOrgId) : usageRepo.count();
        long apiErrors = scopedOrgId != null
                ? usageRepo.countByOrganizationIdAndStatusCodeGreaterThanEqual(scopedOrgId, 400)
                : usageRepo.findTop100ByOrderByCreatedAtDesc().stream().filter(u -> u.getStatusCode() >= 400).count();
        double errRate = apiTotal == 0 ? 0.0 : Math.round((apiErrors * 10000.0) / apiTotal) / 100.0;

        var deliveries = scopedOrgId != null ? deliveryRepo.findTop100ByOrganizationIdOrderByCreatedAtDesc(scopedOrgId) : deliveryRepo.findTop100ByOrderByCreatedAtDesc();
        long delivered = deliveries.stream().filter(d -> "DELIVERED".equals(d.getStatus())).count();
        long failed = deliveries.stream().filter(d -> "DEAD_LETTER".equals(d.getStatus()) || "BLOCKED_SSRF".equals(d.getStatus())).count();

        long publishedWl = (scopedOrgId != null ? whiteLabelRepo.findByOrganizationIdOrderByVersionDesc(scopedOrgId) : whiteLabelRepo.findAll())
                .stream().filter(w -> "PUBLISHED".equals(w.getStatus())).count();
        long activeDomains = (scopedOrgId != null ? domainRepo.findByOrganizationIdOrderByCreatedAtDesc(scopedOrgId) : domainRepo.findAll())
                .stream().filter(d -> "ACTIVE".equals(d.getStatus())).count();
        long activeSso = (scopedOrgId != null ? ssoRepo.findByOrganizationId(scopedOrgId).stream().toList() : ssoRepo.findAll())
                .stream().filter(s -> "ACTIVE".equals(s.getStatus())).count();

        return new EcosystemAnalyticsDto(
                totalApps, approvedApps, partners, verifiedPartners, catalogCount, installs,
                apiTotal, apiErrors, errRate, deliveries.size(), delivered, failed,
                publishedWl, activeDomains, activeSso
        );
    }
}
