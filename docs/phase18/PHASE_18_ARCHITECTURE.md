# HireFlow — Phase 18 Architecture Overview

## 1. Purpose & Integration Strategy
Phase 18 evolves HireFlow's modular monolith into an event-driven Recruitment Workflow Automation and Intelligent Hiring Operations platform while preserving every Phase 1–14 module (`auth`, `enterprise`, `assessment`, `interview`, `realtime`, `notification`, `ai`, `ecosystem`, `global`).

## 2. Reused Existing Foundations
- **Multi-Tenancy & RBAC:** `TenantAccessService` (`resolveOrganization`, `requireMember`, `requireOrgRole`, `recordAudit`), Spring Security stateless JWT authentication + `@PreAuthorize`.
- **Phase 7 Recruitment Pipeline:** `RecruitmentApplicationController` emits `RecruitmentWorkflowEvent` on application intake (`APPLICATION_SUBMITTED`) and pipeline stage moves (`STAGE_CHANGED`).
- **Phase 9 & 12 Automations:** Existing `workflow_automations` and `workflow_executions` tables and endpoints (`/api/v1/ai/workflows*`) remain untouched for backward compatibility.
- **Interview & Assessment Modules:** `InterviewRepository`, `InterviewParticipantRepository`, `InterviewFeedbackRepository`, `interviewer_availability`, `AssessmentRepository`, and `SubmissionRepository`.
- **Communication Transports:** `NotificationService` (persistent in-app alerts) and `EmailService` (honest SMTP readiness check via `app.mail.enabled` and TCP reachability probe).
- **Rate Limiting:** `RateLimitFilter` covers `/api/v1/workflows/` requests via `TenantCacheService`.

## 3. Core Backend Components (`com.hireflow.workflow.*`)
- **Builder & Rules:** `WorkflowBuilderService` (visual DAG builder, version snapshots, graph validator, safe rule management)
- **Execution Engine:** `WorkflowExecutionEngineService` (pinned version consistency, idempotency keys, lock leases, retry & DLQ states, manual decision gates)
- **Approvals:** `ApprovalWorkflowService` (single-level, multi-level, sequential chains, delegation, rejection reason enforcement)
- **Interview & Assessment Ops:** `InterviewAssessmentAutomationService` (availability checks, panel scheduling, coding assessment assignment)
- **Communication:** `CommunicationAutomationService` (versioned templates, XSS-safe variable substitution, honest delivery states)
- **SLA & Escalation:** `SlaEscalationService` (configurable policies, scheduled 5-minute overdue sweep `@Scheduled(fixedDelay = 300000)`, idempotent escalations)
- **Analytics & Governance:** `WorkflowAnalyticsService`, `WorkflowGovernanceService`

## 4. Frontend Module Map (`src/pages/Workflows/*`)
- `/workflows` -> `WorkflowManagementPage`
- `/workflows/builder` & `/workflows/builder/:id` -> `WorkflowBuilderPage`
- `/workflows/executions` -> `WorkflowExecutionPage`
- `/workflows/executions/:id` -> `WorkflowExecutionDetailsPage`
- `/workflows/approvals` -> `ApprovalManagementPage`
- `/workflows/pending-approvals` -> `PendingApprovalsPage`
- `/workflows/escalations` -> `EscalationManagementPage`
- `/workflows/templates` -> `CommunicationTemplatePage`
- `/workflows/analytics` -> `RecruitmentAutomationAnalyticsPage`

## 5. Known Limitations & External Dependencies
- External email delivery requires configuring real SMTP settings (`APP_MAIL_ENABLED=true`, `SMTP_HOST`, credentials) and a JavaMail transport bean; otherwise `EMAIL` dispatches report `PROVIDER_NOT_CONFIGURED`.
- External calendar invites (Google/Outlook) and LiveKit video rooms depend on organization integrations / external credentials configured in Phase 4/14.
- Local builds currently use pre-cached `.m2` dependencies + `javac --release 17` until `mvn` / `mvnw` is installed on the host.
