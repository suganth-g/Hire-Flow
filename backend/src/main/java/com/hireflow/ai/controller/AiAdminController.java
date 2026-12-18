package com.hireflow.ai.controller;

import com.hireflow.ai.entity.*;
import com.hireflow.ai.repository.*;
import com.hireflow.ai.service.AiGatewayService;
import com.hireflow.ai.service.AiOrchestrationService;
import com.hireflow.common.dto.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/ai")
@PreAuthorize("hasRole('ADMIN')")
public class AiAdminController {

    public record UpdateProviderRequest(boolean enabled, String modelName, int timeoutMs, int maxRetries, int priorityOrder) {}
    public record UpdateModelRequest(boolean enabled, boolean isDefault, double temperature, int maxTokens) {}
    public record CreatePromptVersionRequest(String systemPrompt, String userPromptTemplate, String outputSchemaHint) {}
    public record UpdateOrgLimitRequest(boolean aiEnabled, int monthlyCallLimit, int monthlyTokenLimit, boolean allowExternalProvider, boolean dataMinimizationEnabled) {}
    public record CreateEvaluationRequest(Long organizationId, String modelName, String taskType, int accuracyRating, boolean fairnessCheckPassed, String notes) {}

    public record AdminOverviewDto(
            boolean externalProviderConfigured,
            boolean circuitBreakerOpen,
            int consecutiveFailures,
            long totalExecutions,
            long failedOrFallbackExecutions,
            long totalTokensUsed,
            double totalEstimatedCostCents,
            long promptInjectionBlocks,
            long humanApprovalsCount,
            int activeProvidersCount,
            int activeModelsCount
    ) {}

    public record ExecutionDto(
            Long id, Long organizationId, Long userId, String taskType, String providerName,
            String modelName, String promptVersion, String status, int tokensUsed,
            double estimatedCostCents, long durationMs, boolean outputValidated,
            boolean humanApproved, String errorMessage, Instant createdAt
    ) {}

    private final AiOrchestrationService orchestration;
    private final AiGatewayService gateway;
    private final AiExecutionRepository executionRepo;
    private final AiEvaluationRecordRepository evalRepo;
    private final AiApprovalRecordRepository approvalRepo;
    private final AiGovernanceEventRepository governanceRepo;

    public AiAdminController(
            AiOrchestrationService orchestration,
            AiGatewayService gateway,
            AiExecutionRepository executionRepo,
            AiEvaluationRecordRepository evalRepo,
            AiApprovalRecordRepository approvalRepo,
            AiGovernanceEventRepository governanceRepo) {
        this.orchestration = orchestration;
        this.gateway = gateway;
        this.executionRepo = executionRepo;
        this.evalRepo = evalRepo;
        this.approvalRepo = approvalRepo;
        this.governanceRepo = governanceRepo;
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<AdminOverviewDto>> overview() {
        List<AiExecution> executions = executionRepo.findAllByOrderByCreatedAtDesc();
        long failedOrFallback = executions.stream()
                .filter(e -> !"COMPLETED".equalsIgnoreCase(e.getStatus()) || "FALLBACK_DETERMINISTIC".equalsIgnoreCase(e.getProviderName()))
                .count();
        long tokens = executions.stream().mapToLong(AiExecution::getTokensUsed).sum();
        double cost = Math.round(executions.stream().mapToDouble(AiExecution::getEstimatedCostCents).sum() * 10000.0) / 10000.0;
        long injections = governanceRepo.findAllByOrderByCreatedAtDesc().stream()
                .filter(g -> "PROMPT_INJECTION_BLOCKED".equalsIgnoreCase(g.getEventType()))
                .count();
        int activeProviders = (int) orchestration.listProviders().stream().filter(AiOrchestrationService.ProviderStatusDto::enabled).count();
        int activeModels = (int) orchestration.listModels().stream().filter(AiModelConfiguration::isEnabled).count();

        AdminOverviewDto dto = new AdminOverviewDto(
                gateway.isConfigured(), gateway.isCircuitOpen(), gateway.getConsecutiveFailures(),
                executions.size(), failedOrFallback, tokens, cost, injections,
                approvalRepo.count(), activeProviders, activeModels
        );
        return ResponseEntity.ok(ApiResponse.ok("AI governance overview loaded", dto));
    }

    @GetMapping("/providers")
    public ResponseEntity<ApiResponse<List<AiOrchestrationService.ProviderStatusDto>>> providers() {
        return ResponseEntity.ok(ApiResponse.ok("AI providers loaded", orchestration.listProviders()));
    }

    @PutMapping("/providers/{id}")
    public ResponseEntity<ApiResponse<Map<String, String>>> updateProvider(
            Authentication auth, @PathVariable Long id, @RequestBody UpdateProviderRequest req) {
        orchestration.updateProvider(id, req.enabled(), req.modelName(), req.timeoutMs(), req.maxRetries(), req.priorityOrder(), auth.getName());
        return ResponseEntity.ok(ApiResponse.ok("AI provider updated", Map.of("status", "updated")));
    }

    @GetMapping("/models")
    public ResponseEntity<ApiResponse<List<AiModelConfiguration>>> models() {
        return ResponseEntity.ok(ApiResponse.ok("AI models loaded", orchestration.listModels()));
    }

    @PutMapping("/models/{id}")
    public ResponseEntity<ApiResponse<AiModelConfiguration>> updateModel(
            Authentication auth, @PathVariable Long id, @RequestBody UpdateModelRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("AI model updated",
                orchestration.updateModel(id, req.enabled(), req.isDefault(), req.temperature(), req.maxTokens(), auth.getName())));
    }

    @GetMapping("/prompts")
    public ResponseEntity<ApiResponse<List<AiPromptTemplate>>> prompts() {
        return ResponseEntity.ok(ApiResponse.ok("Prompt templates loaded", orchestration.listPromptTemplates()));
    }

    @GetMapping("/prompts/{id}/versions")
    public ResponseEntity<ApiResponse<List<AiPromptVersion>>> promptVersions(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Prompt versions loaded", orchestration.listPromptVersions(id)));
    }

    @PostMapping("/prompts/{id}/versions")
    public ResponseEntity<ApiResponse<AiPromptVersion>> createPromptVersion(
            Authentication auth, @PathVariable Long id, @RequestBody CreatePromptVersionRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Prompt version created",
                orchestration.createPromptVersion(id, req.systemPrompt(), req.userPromptTemplate(), req.outputSchemaHint(), auth.getName())));
    }

    @PostMapping("/prompts/{id}/activate/{version}")
    public ResponseEntity<ApiResponse<AiPromptTemplate>> activatePromptVersion(
            Authentication auth, @PathVariable Long id, @PathVariable int version) {
        return ResponseEntity.ok(ApiResponse.ok("Prompt version activated",
                orchestration.activatePromptVersion(id, version, auth.getName())));
    }

    @GetMapping("/executions")
    public ResponseEntity<ApiResponse<List<ExecutionDto>>> executions() {
        List<ExecutionDto> rows = executionRepo.findAllByOrderByCreatedAtDesc().stream()
                .limit(100)
                .map(e -> new ExecutionDto(
                        e.getId(), e.getOrganizationId(), e.getUserId(), e.getTaskType(),
                        e.getProviderName(), e.getModelName(), e.getPromptVersion(), e.getStatus(),
                        e.getTokensUsed(), e.getEstimatedCostCents(), e.getDurationMs(),
                        e.isOutputValidated(), e.isHumanApproved(), e.getErrorMessage(), e.getCreatedAt()
                )).toList();
        return ResponseEntity.ok(ApiResponse.ok("AI executions loaded", rows));
    }

    @GetMapping("/limits/{organizationId}")
    public ResponseEntity<ApiResponse<AiOrchestrationService.OrgLimitDto>> getLimits(@PathVariable Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Organization AI limits loaded",
                orchestration.toOrgLimitDto(orchestration.getOrCreateOrgLimit(organizationId))));
    }

    @PutMapping("/limits/{organizationId}")
    public ResponseEntity<ApiResponse<AiOrchestrationService.OrgLimitDto>> updateLimits(
            Authentication auth, @PathVariable Long organizationId, @RequestBody UpdateOrgLimitRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Organization AI limits updated",
                orchestration.updateOrgLimit(organizationId, req.aiEnabled(), req.monthlyCallLimit(),
                        req.monthlyTokenLimit(), req.allowExternalProvider(), req.dataMinimizationEnabled(), auth.getName())));
    }

    @GetMapping("/governance-events")
    public ResponseEntity<ApiResponse<List<AiGovernanceEvent>>> governanceEvents() {
        return ResponseEntity.ok(ApiResponse.ok("Governance events loaded",
                governanceRepo.findAllByOrderByCreatedAtDesc().stream().limit(100).toList()));
    }

    @GetMapping("/evaluations")
    public ResponseEntity<ApiResponse<List<AiEvaluationRecord>>> evaluations() {
        return ResponseEntity.ok(ApiResponse.ok("AI evaluations loaded", evalRepo.findAllByOrderByCreatedAtDesc()));
    }

    @PostMapping("/evaluations")
    public ResponseEntity<ApiResponse<AiEvaluationRecord>> recordEvaluation(
            Authentication auth, @RequestBody CreateEvaluationRequest req) {
        AiEvaluationRecord rec = new AiEvaluationRecord();
        rec.setOrganizationId(req.organizationId());
        rec.setModelName(req.modelName());
        rec.setTaskType(req.taskType());
        rec.setEvaluatorEmail(auth.getName());
        rec.setAccuracyRating(Math.max(1, Math.min(5, req.accuracyRating())));
        rec.setFairnessCheckPassed(req.fairnessCheckPassed());
        rec.setNotes(req.notes());
        return ResponseEntity.ok(ApiResponse.ok("Evaluation recorded", evalRepo.save(rec)));
    }

    @GetMapping("/approvals")
    public ResponseEntity<ApiResponse<List<AiApprovalRecord>>> approvals() {
        return ResponseEntity.ok(ApiResponse.ok("AI approval records loaded", approvalRepo.findAllByOrderByCreatedAtDesc()));
    }
}
