# Phase 19 Architecture — Enterprise Talent Acquisition CRM & Candidate Relationship Management

## 1. Overview
Phase 19 extends HireFlow's modular monolith (Java 21 / Spring Boot / PostgreSQL + Flyway / React + TypeScript) into a tenant-isolated **Talent Acquisition CRM & Candidate Relationship Management** platform while preserving all existing Phase 1–14 and Phase 18 capabilities.

## 2. Reusable Existing Modules Integrated
Phase 19 avoids duplicating existing infrastructure by integrating directly with:
- **Multi-Tenant Access & RBAC**: `TenantAccessService` (`com.hireflow.enterprise.service.TenantAccessService`) for organization scoping and role validation (`ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`, `ADMIN`, `MEMBER`).
- **Rate Limiting**: `RateLimitFilter` (`com.hireflow.platform.security.RateLimitFilter`) enforces a dedicated `"crm"` rate-limit bucket on `/api/v1/crm/**`.
- **AI Governance & Execution Tracking**: `AiOrchestrationService` (`com.hireflow.ai.service.AiOrchestrationService`) records every Talent Rediscovery inference run inside Phase 12's auditable AI execution log (`ai_executions`).
- **Privacy Retention & Legal Holds**: `OrganizationRetentionSettingRepository` (`com.hireflow.privacy.repository.OrganizationRetentionSettingRepository`) enforces organization-level `legalHoldEnabled` checks during CRM candidate deletion requests.
- **Communications & Notifications**: `CommunicationAutomationService` (Phase 18) and `EmailService` + `NotificationService` handle outreach dispatching without claiming delivery when external SMTP (`APP_MAIL_ENABLED=false`) is unconfigured.
- **Core ATS Jobs & Users**: Foreign keys to `organizations`, `users`, and `job_postings` (`JobPostingRepository`, `UserRepository`).

## 3. System Component Architecture
```
[React + TypeScript SPA (12 CRM Pages in src/pages/CRM/)]
        |  crmApi (src/services/hireflowApi.ts)
        v
[RateLimitFilter ("crm" bucket) -> Spring Security JWT + @PreAuthorize]
        |
        v
[Phase19CrmController (/api/v1/crm/**)]
   |---> CandidateCrmService ---------------> candidate_crm_profiles, tags, notes, activities, relationships
   |---> TalentPoolAndSourcingService -------> talent_pools, memberships, candidate_sources
   |---> EngagementAndPrivacyService --------> communication_preferences, consent_records, privacy_requests, engagement_events
   |        `---> Phase 18 CommunicationAutomationService & EmailService
   |        `---> Phase 11 OrganizationRetentionSettingRepository (legal hold check)
   |---> TalentRediscoveryService -----------> saved_talent_searches, talent_rediscovery_results
   |        `---> Phase 12 AiOrchestrationService (execution observability)
   |---> CampaignReferralAnalyticsService ---> recruitment_campaigns, campaign_memberships, employee_referrals, crm_recruiter_tasks
   |---> CrmAuditAndScoringHelper -----------> crm_audit_events, transparent engagement indicator calculation
        |
        v
[PostgreSQL Schema (Flyway V14__phase19_talent_crm.sql — 18 tenant-scoped tables)]
```

## 4. UI Navigation & Design Continuity
All 12 Phase 19 views live under `src/pages/CRM/` and preserve HireFlow's existing light enterprise design tokens (`#FFFFFF`, `#F8FAFC`, `#0F172A`, `#64748B`, `#2563EB`, `#E2E8F0`) with full React Query loading, error, pagination, modal/drawer, and confirmation states.
