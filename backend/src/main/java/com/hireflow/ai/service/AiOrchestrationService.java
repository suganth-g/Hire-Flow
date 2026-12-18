package com.hireflow.ai.service;

import com.hireflow.ai.entity.*;
import com.hireflow.ai.repository.*;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import jakarta.annotation.PreDestroy;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.*;
import java.util.regex.Pattern;

/**
 * Central AI orchestration engine managing prompt versions, quotas, cost estimation,
 * prompt-injection defense, output validation, fallback handling, and governance logs.
 */
@Service
public class AiOrchestrationService {

    private static final List<Pattern> INJECTION_PATTERNS = List.of(
            Pattern.compile("ignore\\s+(all\\s+|previous\\s+|above\\s+)*instructions", Pattern.CASE_INSENSITIVE),
            Pattern.compile("reveal\\s+(your\\s+|the\\s+)?system\\s+prompt", Pattern.CASE_INSENSITIVE),
            Pattern.compile("bypass\\s+(tenant|security|auth|rbac|approval)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("(act\\s+as|switch\\s+to)\\s+(super_?admin|root|admin)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("(show|dump|leak|export)\\s+(all\\s+)?(organizations|tenants|api_?keys|passwords|secrets)", Pattern.CASE_INSENSITIVE)
    );

    public record OrchestrationResult(
            Long executionId,
            String output,
            String providerUsed,
            String modelUsed,
            String promptVersion,
            int tokensUsed,
            double estimatedCostCents,
            long durationMs,
            boolean fallbackUsed,
            boolean outputValidated
    ) {}

    public record ProviderStatusDto(
            Long id,
            String providerName,
            String modelName,
            String endpointUrl,
            String apiKeyEnvVar,
            boolean keyConfigured,
            boolean enabled,
            int maxTokens,
            int timeoutMs,
            int maxRetries,
            int priorityOrder
    ) {}

    public record OrgLimitDto(
            Long organizationId,
            boolean aiEnabled,
            int monthlyCallLimit,
            int monthlyTokenLimit,
            long currentPeriodCalls,
            long currentPeriodTokens,
            boolean allowExternalProvider,
            boolean dataMinimizationEnabled
    ) {}

    private final AiGatewayService aiGateway;
    private final AiModelConfigurationRepository modelRepo;
    private final AiPromptTemplateRepository templateRepo;
    private final AiPromptVersionRepository versionRepo;
    private final AiExecutionRepository executionRepo;
    private final AiOrganizationLimitRepository limitRepo;
    private final AiApprovalRecordRepository approvalRepo;
    private final AiGovernanceEventRepository governanceRepo;
    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate requiresNewTx;
    private final ExecutorService asyncExecutor = Executors.newFixedThreadPool(4);

    public AiOrchestrationService(
            AiGatewayService aiGateway,
            AiModelConfigurationRepository modelRepo,
            AiPromptTemplateRepository templateRepo,
            AiPromptVersionRepository versionRepo,
            AiExecutionRepository executionRepo,
            AiOrganizationLimitRepository limitRepo,
            AiApprovalRecordRepository approvalRepo,
            AiGovernanceEventRepository governanceRepo,
            JdbcTemplate jdbcTemplate,
            PlatformTransactionManager transactionManager) {
        this.aiGateway = aiGateway;
        this.modelRepo = modelRepo;
        this.templateRepo = templateRepo;
        this.versionRepo = versionRepo;
        this.executionRepo = executionRepo;
        this.limitRepo = limitRepo;
        this.approvalRepo = approvalRepo;
        this.governanceRepo = governanceRepo;
        this.jdbcTemplate = jdbcTemplate;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @PreDestroy
    public void shutdown() {
        asyncExecutor.shutdown();
    }

    public boolean containsPromptInjection(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        return INJECTION_PATTERNS.stream().anyMatch(p -> p.matcher(text).find());
    }

    public String redactSensitivePii(String input) {
        if (input == null) {
            return "";
        }
        String sanitized = input.replaceAll("\\b\\d{3}-\\d{2}-\\d{4}\\b", "[REDACTED-ID]");
        sanitized = sanitized.replaceAll("(?i)(sk-[a-z0-9]{12,}|AIza[0-9A-Za-z_-]{16,})", "[REDACTED-KEY]");
        return sanitized;
    }

    @Transactional
    public OrchestrationResult executeTask(
            Long organizationId,
            Long userId,
            String actorEmail,
            String taskType,
            String templateKey,
            String userInput,
            String deterministicFallback) {
        long start = System.currentTimeMillis();
        AiOrganizationLimit limit = getOrCreateOrgLimit(organizationId);
        if (!limit.isAiEnabled()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "AI features are disabled for this organization");
        }

        Instant thirtyDaysAgo = Instant.now().minus(30, ChronoUnit.DAYS);
        if (organizationId != null) {
            List<AiExecution> recent = executionRepo.findByOrganizationIdAndCreatedAtAfter(organizationId, thirtyDaysAgo);
            long calls = recent.size();
            long tokens = recent.stream().mapToLong(AiExecution::getTokensUsed).sum();
            if (calls >= limit.getMonthlyCallLimit() || tokens >= limit.getMonthlyTokenLimit()) {
                logGovernance(organizationId, actorEmail, "ORG_LIMIT_EXCEEDED", "WARN",
                        "Organization exceeded AI call/token quota (" + calls + "/" + limit.getMonthlyCallLimit() + ")");
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Organization AI usage limit exceeded for current billing window");
            }
        }

        if (containsPromptInjection(userInput)) {
            logGovernance(organizationId, actorEmail, "PROMPT_INJECTION_BLOCKED", "HIGH",
                    "Blocked potential prompt injection in task " + taskType);
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Input rejected by AI safety filter: instruction override attempts are not permitted");
        }

        PromptBundle prompt = resolvePrompt(templateKey);
        String sanitizedInput = limit.isDataMinimizationEnabled() ? redactSensitivePii(userInput) : (userInput != null ? userInput : "");
        String clippedInput = sanitizedInput.length() > 6000 ? sanitizedInput.substring(0, 6000) : sanitizedInput;

        AiModelConfiguration model = modelRepo.findAllByOrderByIsDefaultDescIdAsc().stream()
                .filter(AiModelConfiguration::isEnabled)
                .findFirst()
                .orElse(null);
        String modelName = model != null ? model.getModelKey() : aiGateway.getModel();

        boolean useExternal = limit.isAllowExternalProvider() && aiGateway.isConfigured() && !aiGateway.isCircuitOpen();
        String output;
        String providerUsed;
        boolean fallbackUsed;
        String status = "COMPLETED";
        String errorMessage = null;

        try {
            if (useExternal) {
                String candidate = aiGateway.completeWithFeature(taskType, prompt.systemPrompt(), clippedInput, "__FALLBACK__");
                if ("__FALLBACK__".equals(candidate) || candidate == null || candidate.isBlank()) {
                    output = deterministicFallback;
                    providerUsed = "FALLBACK_DETERMINISTIC";
                    fallbackUsed = true;
                } else {
                    output = candidate;
                    providerUsed = "OPENAI_COMPATIBLE";
                    fallbackUsed = false;
                }
            } else {
                output = deterministicFallback;
                providerUsed = "FALLBACK_DETERMINISTIC";
                fallbackUsed = true;
            }
        } catch (Exception ex) {
            output = deterministicFallback;
            providerUsed = "FALLBACK_DETERMINISTIC";
            fallbackUsed = true;
            status = "FALLBACK_RECOVERED";
            errorMessage = ex.getMessage();
        }

        boolean outputValidated = output != null && !output.isBlank() && output.length() <= 50_000;
        if (!outputValidated) {
            output = deterministicFallback;
            fallbackUsed = true;
            status = "OUTPUT_REPLACED";
        }

        long durationMs = Math.max(1L, System.currentTimeMillis() - start);
        int estInputTokens = Math.max(1, clippedInput.length() / 4);
        int estOutputTokens = Math.max(1, output.length() / 4);
        int totalTokens = estInputTokens + estOutputTokens;
        double estCost = fallbackUsed || model == null ? 0.0
                : ((estInputTokens / 1000.0) * model.getCostPer1kInputCents())
                + ((estOutputTokens / 1000.0) * model.getCostPer1kOutputCents());

        AiExecution exec = new AiExecution();
        exec.setOrganizationId(organizationId);
        exec.setUserId(userId);
        exec.setTaskType(taskType);
        exec.setProviderName(providerUsed);
        exec.setModelName(fallbackUsed ? "hireflow-deterministic-v1" : modelName);
        exec.setPromptVersion("v" + prompt.version());
        exec.setStatus(status);
        exec.setTokensUsed(totalTokens);
        exec.setEstimatedCostCents(Math.round(estCost * 10000.0) / 10000.0);
        exec.setDurationMs(durationMs);
        exec.setOutputValidated(outputValidated);
        exec.setHumanApproved(false);
        exec.setInputSummary(clippedInput.substring(0, Math.min(240, clippedInput.length())));
        exec.setErrorMessage(errorMessage);
        exec = executionRepo.save(exec);

        recordUsageRow(organizationId, providerUsed, taskType, fallbackUsed ? "hireflow-deterministic-v1" : modelName,
                "v" + prompt.version(), totalTokens, exec.getEstimatedCostCents(), durationMs);

        return new OrchestrationResult(
                exec.getId(), output, providerUsed, exec.getModelName(), exec.getPromptVersion(),
                totalTokens, exec.getEstimatedCostCents(), durationMs, fallbackUsed, outputValidated
        );
    }

    public CompletableFuture<OrchestrationResult> executeTaskAsync(
            Long organizationId,
            Long userId,
            String actorEmail,
            String taskType,
            String templateKey,
            String userInput,
            String deterministicFallback) {
        return CompletableFuture.supplyAsync(() ->
                        executeTask(organizationId, userId, actorEmail, taskType, templateKey, userInput, deterministicFallback),
                asyncExecutor);
    }

    @Transactional
    public AiApprovalRecord recordApproval(
            Long organizationId, Long executionId, String resourceType, String resourceId,
            boolean approved, String reviewerEmail, String notes) {
        if (executionId != null) {
            executionRepo.findById(executionId).ifPresent(e -> {
                if (organizationId.equals(e.getOrganizationId())) {
                    e.setHumanApproved(approved);
                    executionRepo.save(e);
                }
            });
        }
        AiApprovalRecord rec = new AiApprovalRecord();
        rec.setOrganizationId(organizationId);
        rec.setExecutionId(executionId);
        rec.setResourceType(resourceType);
        rec.setResourceId(resourceId);
        rec.setApproved(approved);
        rec.setReviewerEmail(reviewerEmail);
        rec.setCorrectionNotes(notes);
        rec = approvalRepo.save(rec);
        logGovernance(organizationId, reviewerEmail, "HUMAN_AI_REVIEW", "INFO",
                resourceType + " #" + resourceId + " review=" + approved);
        return rec;
    }

    public AiGovernanceEvent logGovernance(Long orgId, String actorEmail, String eventType, String severity, String details) {
        return requiresNewTx.execute(status -> {
            AiGovernanceEvent evt = new AiGovernanceEvent();
            evt.setOrganizationId(orgId);
            evt.setActorEmail(actorEmail != null ? actorEmail : "system");
            evt.setEventType(eventType);
            evt.setSeverity(severity != null ? severity.toUpperCase(Locale.ROOT) : "INFO");
            evt.setDetails(details);
            return governanceRepo.save(evt);
        });
    }

    @Transactional
    public AiOrganizationLimit getOrCreateOrgLimit(Long organizationId) {
        if (organizationId == null) {
            AiOrganizationLimit fallback = new AiOrganizationLimit();
            fallback.setOrganizationId(1L);
            return fallback;
        }
        return limitRepo.findByOrganizationId(organizationId).orElseGet(() -> {
            AiOrganizationLimit limit = new AiOrganizationLimit();
            limit.setOrganizationId(organizationId);
            return limitRepo.save(limit);
        });
    }

    @Transactional
    public OrgLimitDto updateOrgLimit(Long orgId, boolean aiEnabled, int callLimit, int tokenLimit,
                                      boolean allowExternal, boolean dataMinimization, String actorEmail) {
        AiOrganizationLimit l = getOrCreateOrgLimit(orgId);
        l.setAiEnabled(aiEnabled);
        l.setMonthlyCallLimit(Math.max(1, callLimit));
        l.setMonthlyTokenLimit(Math.max(1000, tokenLimit));
        l.setAllowExternalProvider(allowExternal);
        l.setDataMinimizationEnabled(dataMinimization);
        l.setUpdatedAt(Instant.now());
        limitRepo.save(l);
        logGovernance(orgId, actorEmail, "ORG_LIMIT_UPDATED", "INFO",
                "Updated AI limits: calls=" + callLimit + ", external=" + allowExternal);
        return toOrgLimitDto(l);
    }

    public OrgLimitDto toOrgLimitDto(AiOrganizationLimit l) {
        Instant since = Instant.now().minus(30, ChronoUnit.DAYS);
        List<AiExecution> recent = executionRepo.findByOrganizationIdAndCreatedAtAfter(l.getOrganizationId(), since);
        long calls = recent.size();
        long tokens = recent.stream().mapToLong(AiExecution::getTokensUsed).sum();
        return new OrgLimitDto(l.getOrganizationId(), l.isAiEnabled(), l.getMonthlyCallLimit(),
                l.getMonthlyTokenLimit(), calls, tokens, l.isAllowExternalProvider(), l.isDataMinimizationEnabled());
    }

    @Transactional(readOnly = true)
    public List<ProviderStatusDto> listProviders() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, provider_name, model_name, endpoint_url, api_key_env_var, enabled, max_tokens, timeout_ms, max_retries, priority_order FROM ai_provider_configs ORDER BY priority_order ASC, id ASC");
        return rows.stream().map(r -> {
            String envVar = String.valueOf(r.get("api_key_env_var"));
            boolean keyPresent = "AI_API_KEY".equals(envVar) ? aiGateway.isConfigured() : System.getenv(envVar) != null;
            return new ProviderStatusDto(
                    ((Number) r.get("id")).longValue(),
                    String.valueOf(r.get("provider_name")),
                    String.valueOf(r.get("model_name")),
                    String.valueOf(r.get("endpoint_url")),
                    envVar,
                    keyPresent,
                    Boolean.TRUE.equals(r.get("enabled")),
                    ((Number) r.get("max_tokens")).intValue(),
                    ((Number) r.get("timeout_ms")).intValue(),
                    ((Number) r.get("max_retries")).intValue(),
                    ((Number) r.get("priority_order")).intValue()
            );
        }).toList();
    }

    @Transactional
    public void updateProvider(Long id, boolean enabled, String modelName, int timeoutMs, int maxRetries, int priorityOrder, String actorEmail) {
        int updated = jdbcTemplate.update(
                "UPDATE ai_provider_configs SET enabled = ?, model_name = ?, timeout_ms = ?, max_retries = ?, priority_order = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                enabled, modelName, Math.max(1000, timeoutMs), Math.max(0, maxRetries), Math.max(1, priorityOrder), id);
        if (updated == 0) {
            throw new ResourceNotFoundException("AI provider config not found");
        }
        logGovernance(null, actorEmail, "PROVIDER_CONFIG_UPDATED", "INFO", "Updated provider #" + id + " enabled=" + enabled);
    }

    @Transactional(readOnly = true)
    public List<AiModelConfiguration> listModels() {
        return modelRepo.findAllByOrderByIsDefaultDescIdAsc();
    }

    @Transactional
    public AiModelConfiguration updateModel(Long id, boolean enabled, boolean isDefault, double temperature, int maxTokens, String actorEmail) {
        AiModelConfiguration m = modelRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Model config not found"));
        if (isDefault) {
            for (AiModelConfiguration other : modelRepo.findAll()) {
                other.setDefault(false);
                modelRepo.save(other);
            }
        }
        m.setEnabled(enabled);
        m.setDefault(isDefault);
        m.setTemperature(Math.max(0.0, Math.min(1.5, temperature)));
        m.setMaxTokens(Math.max(128, maxTokens));
        m = modelRepo.save(m);
        logGovernance(null, actorEmail, "MODEL_CONFIG_UPDATED", "INFO", "Updated model " + m.getModelKey());
        return m;
    }

    @Transactional(readOnly = true)
    public List<AiPromptTemplate> listPromptTemplates() {
        return templateRepo.findAllByOrderByCategoryAscIdAsc();
    }

    @Transactional(readOnly = true)
    public List<AiPromptVersion> listPromptVersions(Long templateId) {
        return versionRepo.findByTemplateIdOrderByVersionDesc(templateId);
    }

    @Transactional
    public AiPromptVersion createPromptVersion(Long templateId, String systemPrompt, String userPromptTemplate, String schemaHint, String actorEmail) {
        AiPromptTemplate tpl = templateRepo.findById(templateId)
                .orElseThrow(() -> new ResourceNotFoundException("Prompt template not found"));
        int nextVer = versionRepo.findByTemplateIdOrderByVersionDesc(templateId).stream()
                .mapToInt(AiPromptVersion::getVersion).max().orElse(0) + 1;
        AiPromptVersion v = new AiPromptVersion();
        v.setTemplateId(templateId);
        v.setVersion(nextVer);
        v.setSystemPrompt(systemPrompt);
        v.setUserPromptTemplate(userPromptTemplate);
        v.setOutputSchemaHint(schemaHint);
        v.setCreatedByEmail(actorEmail);
        v = versionRepo.save(v);
        tpl.setActiveVersion(nextVer);
        templateRepo.save(tpl);
        logGovernance(tpl.getOrganizationId(), actorEmail, "PROMPT_VERSION_CREATED", "INFO",
                "Created version v" + nextVer + " for " + tpl.getTemplateKey());
        return v;
    }

    @Transactional
    public AiPromptTemplate activatePromptVersion(Long templateId, int version, String actorEmail) {
        AiPromptTemplate tpl = templateRepo.findById(templateId)
                .orElseThrow(() -> new ResourceNotFoundException("Prompt template not found"));
        versionRepo.findByTemplateIdAndVersion(templateId, version)
                .orElseThrow(() -> new ResourceNotFoundException("Prompt version not found"));
        tpl.setActiveVersion(version);
        tpl = templateRepo.save(tpl);
        logGovernance(tpl.getOrganizationId(), actorEmail, "PROMPT_VERSION_ACTIVATED", "INFO",
                "Activated v" + version + " for " + tpl.getTemplateKey());
        return tpl;
    }

    private PromptBundle resolvePrompt(String templateKey) {
        return templateRepo.findByTemplateKey(templateKey)
                .flatMap(t -> versionRepo.findByTemplateIdAndVersion(t.getId(), t.getActiveVersion())
                        .map(v -> new PromptBundle(v.getSystemPrompt(), v.getVersion())))
                .orElse(new PromptBundle("Provide objective, structured recruitment decision-support output.", 1));
    }

    private void recordUsageRow(Long orgId, String provider, String feature, String model, String promptVersion,
                                int tokens, double costCents, long durationMs) {
        jdbcTemplate.update(
                "INSERT INTO ai_usage_logs (organization_id, provider_name, feature_name, model_name, prompt_version, tokens_used, estimated_cost_cents, duration_ms, success) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                orgId, provider, feature, model, promptVersion, tokens, costCents, durationMs, true);
    }

    private record PromptBundle(String systemPrompt, int version) {}
}
