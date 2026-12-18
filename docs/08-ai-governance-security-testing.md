# AI Governance, Responsible AI, Security & Verification

## Responsible AI & Human-in-the-Loop Policy

1. **Decision Support Only**: HireFlow Phase 12 AI outputs are explicitly labeled as recommendations or draft insights. Humans remain accountable for shortlisting, job publishing, workflow approvals, and candidate evaluations.
2. **Prohibited Practices**: No automated rejection/hiring, no demographic or protected-attribute inference, and no emotion/honesty/personality claims from interviews or writing style.
3. **Tenant Isolation & RBAC**: Every Phase 12 endpoint enforces `TenantAccessService` membership/role validation; candidates cannot read recruiter matches, search histories, or evaluator coding reports, and Org A users cannot read/mutate Org B data.

## Security Safeguards

- **Prompt Injection Defense**: Detects instruction-override patterns (`ignore previous instructions`, `reveal system prompt`, `bypass tenant isolation`, `leak api_keys`) across orchestration and Copilot endpoints, blocking execution and logging high-severity `PROMPT_INJECTION_BLOCKED` events.
- **Data Minimization**: Masks SSN-like identifiers and API token patterns before optional outbound provider dispatch when enabled per organization.
- **Admin Governance Console (`/admin/ai` & `/api/v1/admin/ai/**`)**: Protected by `@PreAuthorize("hasRole('ADMIN')")` with visibility into providers (never exposing secret values), models, prompt versions, executions, org quotas, evaluations, approvals, and governance security events.

## Verification Commands

- **Backend Full Integration Suite**:
  - `cd backend` -> `mvn test -B`
  - Executes `HireFlowIntegrationTest`, `Phase11OperationsIntegrationTest`, and `Phase12AiAutomationIntegrationTest` against Flyway migrations `V1`–`V10`.
- **Frontend Verification**:
  - `npm run lint` (`oxlint`)
  - `npm test` (`node --test tests/*.test.mjs`)
  - `npm run build` (`tsc -b && vite build`)
