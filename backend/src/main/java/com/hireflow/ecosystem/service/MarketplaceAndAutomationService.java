package com.hireflow.ecosystem.service;

import com.hireflow.ai.service.WorkflowAutomationService;
import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.ecosystem.entity.IntegrationCatalogItem;
import com.hireflow.ecosystem.entity.IntegrationInstallation;
import com.hireflow.ecosystem.repository.IntegrationCatalogItemRepository;
import com.hireflow.ecosystem.repository.IntegrationInstallationRepository;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.service.TenantAccessService;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.*;

/**
 * Integration Marketplace catalog, tenant-scoped installations with honest
 * verification before CONNECTED status, and Phase 9 Workflow Automation triggers.
 */
@Service
public class MarketplaceAndAutomationService {

    private static final Set<String> ADMIN_ROLES = Set.of("ORG_ADMIN", "ADMIN");
    private static final Set<String> WORKFLOW_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "ADMIN");

    public record CatalogWithInstallDto(
            Long id, String integrationKey, String name, String category, String description,
            String logoUrl, List<String> supportedFeatures, List<String> requiredScopes,
            String authType, String setupInstructions, String providerStatus, String version,
            boolean installed, String connectionStatus, String configSummary,
            Instant lastVerifiedAt, String lastError
    ) {}

    private final IntegrationCatalogItemRepository catalogRepo;
    private final IntegrationInstallationRepository installRepo;
    private final WorkflowAutomationService workflowService;
    private final TenantAccessService tenantAccess;
    private final EcosystemSecurityService security;
    private final RestClient probeClient;

    public MarketplaceAndAutomationService(
            IntegrationCatalogItemRepository catalogRepo,
            IntegrationInstallationRepository installRepo,
            WorkflowAutomationService workflowService,
            TenantAccessService tenantAccess,
            EcosystemSecurityService security) {
        this.catalogRepo = catalogRepo;
        this.installRepo = installRepo;
        this.workflowService = workflowService;
        this.tenantAccess = tenantAccess;
        this.security = security;
        SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(2500);
        rf.setReadTimeout(4000);
        this.probeClient = RestClient.builder().requestFactory(rf).build();
    }

    @Transactional(readOnly = true)
    public List<CatalogWithInstallDto> listCatalogForOrg(String actorEmail, Long orgId, String category) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());

        Map<Long, IntegrationInstallation> byItem = new HashMap<>();
        for (IntegrationInstallation inst : installRepo.findByOrganizationIdOrderByCreatedAtDesc(org.getId())) {
            byItem.put(inst.getCatalogItemId(), inst);
        }
        return catalogRepo.findByPublishedTrueOrderByCategoryAscNameAsc().stream()
                .filter(item -> category == null || category.isBlank() || category.equalsIgnoreCase(item.getCategory()))
                .map(item -> toDto(item, byItem.get(item.getId())))
                .toList();
    }

    @Transactional
    public CatalogWithInstallDto configureAndInstall(
            String actorEmail, Long orgId, String integrationKey,
            String endpointUrl, String credentialToken, String configSummary, boolean verifyNow) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_ROLES);

        IntegrationCatalogItem item = catalogRepo.findByIntegrationKey(integrationKey)
                .orElseThrow(() -> new ResourceNotFoundException("Integration not found: " + integrationKey));

        if ((endpointUrl == null || endpointUrl.isBlank()) && (credentialToken == null || credentialToken.isBlank())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Real provider credentials or verified HTTPS endpoint are required before configuring " + item.getName());
        }
        if (endpointUrl != null && !endpointUrl.isBlank()) {
            security.validateExternalWebhookUrl(endpointUrl, true);
        }

        IntegrationInstallation inst = installRepo.findByOrganizationIdAndCatalogItemId(org.getId(), item.getId())
                .orElseGet(() -> {
                    IntegrationInstallation created = new IntegrationInstallation();
                    created.setOrganizationId(org.getId());
                    created.setCatalogItemId(item.getId());
                    return created;
                });

        String rawConfig = "endpoint=" + (endpointUrl != null ? endpointUrl.trim() : "")
                + "\ntoken=" + (credentialToken != null ? credentialToken.trim() : "");
        inst.setEncryptedConfig(security.encryptSecret(rawConfig));
        inst.setConfigSummary(configSummary != null && !configSummary.isBlank()
                ? configSummary.trim()
                : (endpointUrl != null && !endpointUrl.isBlank() ? endpointUrl.trim() : "Encrypted credential configured"));
        inst.setGrantedScopes(item.getRequiredScopes());
        inst.setInstalledByEmail(actorEmail);
        // Never mark CONNECTED until real verification check passes
        inst.setStatus("PENDING_VERIFICATION");
        inst.setLastError(null);

        if (verifyNow && endpointUrl != null && !endpointUrl.isBlank()) {
            try {
                security.validateExternalWebhookUrl(endpointUrl, true);
                probeClient.get().uri(endpointUrl.trim()).retrieve().toBodilessEntity();
                inst.setStatus("CONNECTED");
                inst.setLastVerifiedAt(Instant.now());
            } catch (Exception ex) {
                inst.setStatus("ERROR");
                inst.setLastError("Provider connection check failed: " + ex.getClass().getSimpleName());
            }
        } else if (verifyNow) {
            inst.setStatus("PENDING_VERIFICATION");
            inst.setLastError("External provider OAuth handshake / endpoint verification not yet completed");
        }

        inst = installRepo.save(inst);
        security.recordAudit(org.getId(), actorEmail, "MARKETPLACE", "INTEGRATION_CONFIGURED",
                "INTEGRATION", item.getIntegrationKey(), "INFO", "Configured status=" + inst.getStatus());
        return toDto(item, inst);
    }

    @Transactional
    public CatalogWithInstallDto disconnect(String actorEmail, Long orgId, String integrationKey) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), ADMIN_ROLES);

        IntegrationCatalogItem item = catalogRepo.findByIntegrationKey(integrationKey)
                .orElseThrow(() -> new ResourceNotFoundException("Integration not found: " + integrationKey));
        IntegrationInstallation inst = installRepo.findByOrganizationIdAndCatalogItemId(org.getId(), item.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Integration is not installed for this organization"));

        inst.setStatus("DISCONNECTED");
        inst.setEncryptedConfig(null);
        inst.setLastError(null);
        inst = installRepo.save(inst);
        security.recordAudit(org.getId(), actorEmail, "MARKETPLACE", "INTEGRATION_DISCONNECTED",
                "INTEGRATION", item.getIntegrationKey(), "WARN", "Disconnected integration " + item.getName());
        return toDto(item, inst);
    }

    /**
     * Bridges integration events into the Phase 9/12 WorkflowAutomationService, enforcing
     * organization permissions and requiring CONNECTED status (or explicit human approval).
     */
    @Transactional
    public WorkflowAutomationService.ExecutionDto triggerIntegrationWorkflow(
            String actorEmail, Long orgId, String integrationKey, String eventType,
            String idempotencyKey, String payloadSummary) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), WORKFLOW_ROLES);

        IntegrationCatalogItem item = catalogRepo.findByIntegrationKey(integrationKey)
                .orElseThrow(() -> new ResourceNotFoundException("Integration not found: " + integrationKey));
        IntegrationInstallation inst = installRepo.findByOrganizationIdAndCatalogItemId(org.getId(), item.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Integration '" + integrationKey + "' is not installed"));
        if (!"CONNECTED".equals(inst.getStatus())) {
            throw new ApiException(HttpStatus.PRECONDITION_FAILED,
                    "Integration '" + item.getName() + "' is '" + inst.getStatus() + "' and must pass live verification before dispatching automated actions");
        }

        return workflowService.trigger(actorEmail, new WorkflowAutomationService.TriggerWorkflowRequest(
                org.getId(), null, eventType, idempotencyKey, 0,
                "[" + item.getName() + "] " + (payloadSummary != null ? payloadSummary : eventType)
        ));
    }

    private CatalogWithInstallDto toDto(IntegrationCatalogItem item, IntegrationInstallation inst) {
        return new CatalogWithInstallDto(
                item.getId(), item.getIntegrationKey(), item.getName(), item.getCategory(), item.getDescription(),
                item.getLogoUrl(),
                Arrays.asList(item.getSupportedFeatures().split(",")),
                Arrays.asList(item.getRequiredScopes().split(",")),
                item.getAuthType(), item.getSetupInstructions(), item.getProviderStatus(), item.getVersion(),
                inst != null && !"DISCONNECTED".equals(inst.getStatus()),
                inst != null ? inst.getStatus() : "NOT_INSTALLED",
                inst != null ? inst.getConfigSummary() : null,
                inst != null ? inst.getLastVerifiedAt() : null,
                inst != null ? inst.getLastError() : null
        );
    }
}
