# Phase 12 Central AI Architecture & Provider Management

## Overview

HireFlow Phase 12 introduces a centralized, provider-independent AI orchestration layer (`AiOrchestrationService`) extending the Phase 5 `AiGatewayService` without breaking existing `/api/v1/ai/{status,interviews/*/summary,submissions/*/analysis,questions}` contracts.

## Core Orchestration Components

- **Provider Configuration (`ai_provider_configs`)**: Stores configurable OpenAI-compatible and fallback providers, timeouts (`timeout_ms`), retry policies (`max_retries`), and priority ordering. API credentials are resolved strictly from server-side environment variables (`AI_API_KEY`); raw secrets are never serialized in API responses or frontend bundles.
- **Model Registry (`ai_model_configurations`)**: Tracks enabled models (`gpt-4o-mini`, `gpt-4o`, `hireflow-deterministic-v1`), token cost estimates per 1K input/output tokens, temperature, and default selection.
- **Versioned Prompt Templates (`ai_prompt_templates`, `ai_prompt_versions`)**: Stores versioned system prompts, user templates, and schema expectations for `RESUME_EXTRACT`, `JD_INTELLIGENCE`, `MATCH_EXPLAIN`, `INTERVIEW_PREP`, `INTERVIEW_ANALYSIS`, `CODING_ASSISTANT`, and `COPILOT_RAG`.
- **Execution Tracking (`ai_executions` & `ai_usage_logs`)**: Records organization ID, user ID, task type, provider used, model version, prompt version, token count, estimated cost in cents, latency (`duration_ms`), output validation result, and error state.
- **Resilient Fallback & Circuit Breaker**: When external credentials (`AI_API_KEY`) are unset, timeouts occur, or the circuit breaker trips, orchestration cleanly degrades to deterministic local decision-support logic (`FALLBACK_DETERMINISTIC`).
- **Per-Organization Quotas & Data Minimization (`ai_organization_limits`)**: Enforces per-tenant monthly call/token quotas (`429 Too Many Requests` when exceeded), external-provider toggles, and PII/key redaction before outbound prompts.

## Provider Setup

1. Set environment variable `AI_API_KEY=<your-provider-key>` on the backend host.
2. Optionally override `app.ai.model` and `app.ai.endpoint` in backend configuration.
3. Manage active models, prompt versions, and tenant limits in the Admin Console (`/admin/ai` -> `/api/v1/admin/ai/**`).
