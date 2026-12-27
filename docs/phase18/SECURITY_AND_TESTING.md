# Phase 18 Security Controls & Test Verification

## 1. Security Invariants Enforced & Verified
1. **Strict Organization Tenant Isolation:** All services validate user identity from Spring Security `Authentication` (never trusting arbitrary frontend tenant headers without membership verification via `TenantAccessService`) and scope every repository query by `organizationId`. Cross-tenant requests return `403 FORBIDDEN`.
2. **RBAC & Approval Authorization:** `ApprovalWorkflowService.decide()` enforces active organization membership AND matching level `assignedRole`, explicit delegate (`delegatedToEmail`), or `ORG_ADMIN` / platform `ADMIN` authority. Unauthorized recruiters or candidates receive `403 FORBIDDEN`, and an immutable `SECURITY` audit event (`UNAUTHORIZED_APPROVAL_ATTEMPT`) is persisted.
3. **Restricted Safe Condition Model (No Code Execution):** `WorkflowGovernanceService` restricts condition fields strictly to an 11-field allowlist (`application.stage`, `candidate.skillsCount`, etc.) and 7 safe comparison operators. Expression injection payloads (`${...}`, `#{...}`, `T(...)`, `Runtime.`, `<script`) are blocked (`400 BAD REQUEST`) and audited (`EXPRESSION_INJECTION_BLOCKED`).
4. **Prohibition on Automated Hiring/Rejection Decisions:** `WorkflowGovernanceService.validateRuleAction()` blocks `AUTO_REJECT`, `AUTO_HIRE`, `REJECT_CANDIDATE`, and `HIRE_CANDIDATE` (`400 BAD REQUEST`). Workflows pause at `APPROVAL` or `MANUAL_DECISION` gates requiring authorized human intervention.
5. **XSS-Safe Template Variable Rendering:** `CommunicationAutomationService.renderSafely()` HTML-escapes all user-supplied variable placeholders (`<script>` -> `&lt;script&gt;`).
6. **Rate Limiting:** `RateLimitFilter` covers `/api/v1/workflows/` requests via `TenantCacheService`.

## 2. Verified Automated Tests (`2026-12-27`)
- **Backend (`Phase18WorkflowIntegrationTest` + full regression across Phases 1–14):** Verified against Spring Boot `3.3.5`, Java `27.0.1.1` (bytecode compiled `--release 17`), Flyway `V1`–`V13`, and H2 PostgreSQL compatibility mode.
- **Frontend:** Verified `npm.cmd run lint` (`oxlint`, 0 errors), `npm.cmd test` (`node --test tests/*.test.mjs`, all tests passing), and `npm.cmd run build` (`tsc -b && vite build`).
