# Phase 19 CRM Modules Reference

## Backend Package Layout (`com.hireflow.crm`)
- `com.hireflow.crm.entity`: 19 JPA entities mapped to the 18 Phase 19 tables and indexes.
- `com.hireflow.crm.repository`: 19 Spring Data JPA repositories with explicit `organizationId` scoping on every query.
- `com.hireflow.crm.dto.CrmPhase19Dtos`: Typed request and response Java records (never exposing raw JPA entities over HTTP).
- `com.hireflow.crm.service`:
  1. **`CandidateCrmService`**: Paginated search, sorting, filtering, creation with normalized-email deduplication, archiving/restoring, tags, visibility-scoped notes, logged manual activities, and job linking (`candidate_relationships`).
  2. **`TalentPoolAndSourcingService`**: Talent pool CRUD, standard & custom categories, bulk candidate assignment/removal, pool ownership/role rules, candidate source tracking, and multi-stage conversion funnels (`SOURCED` -> `APPLIED` -> `INTERVIEWED` -> `HIRED`).
  3. **`EngagementAndPrivacyService`**: Centralized communication timeline, outbound messaging gated by preference + consent checks, manual interaction logging, honest SMTP unconfigured handling (`PROVIDER_NOT_CONFIGURED`), consent capture & automatic withdrawal propagation, and `DATA_ACCESS` / `DATA_EXPORT` / `DELETION` workflows.
  4. **`TalentRediscoveryService`**: Semantic synonym & skill matching across CRM candidates and talent pools against open jobs or custom queries, missing-vs-negative evidence attribution, saved searches, re-run support, and recruiter overrides.
  5. **`CampaignReferralAnalyticsService`**: Campaign lifecycle (`DRAFT`, `ACTIVE`, `PAUSED`, `COMPLETED`, `ARCHIVED`), consent-checked batch campaign outreach, employee referral submission and confidentiality masking, recruiter tasks/reminders, audit event listing, and real database-backed analytics aggregation.
  6. **`CrmAuditAndScoringHelper`**: Script/HTML sanitization, email/phone normalization, protected-attribute blocker, `crm_audit_events` persistence, and non-suitability relationship engagement indicator scoring.
- `com.hireflow.crm.controller.Phase19CrmController`: Unified REST controller at `/api/v1/crm`.

## Frontend Pages (`src/pages/CRM/`)
1. `TalentAcquisitionCRMPage.tsx` (`/crm`) — Directory, duplicate-safe candidate creation, filters, sorting, and pagination.
2. `CandidateCRMProfilePage.tsx` (`/crm/candidates/:id`) — Full CRM profile, skills, experience, job links, tags, notes, activities, and timeline.
3. `TalentPoolManagementPage.tsx` (`/crm/pools`) — Pool directory, custom categories, visibility controls, and pool creation.
4. `TalentPoolDetailsPage.tsx` (`/crm/pools/:id`) — Pool membership table, bulk candidate assignment, availability/interest tracking, and member removal.
5. `CandidateSourcingPage.tsx` (`/crm/sources`) — Channel attribution form and source-to-application/interview/hire funnel comparison.
6. `CandidateEngagementCenterPage.tsx` (`/crm/engagement`) — Unified timeline, outreach dispatcher (displaying `PROVIDER_NOT_CONFIGURED` / `SUPPRESSED_BY_CONSENT` truthfully), and manual call/reply logger.
7. `TalentRediscoveryPage.tsx` (`/crm/rediscovery`) — AI-assisted semantic search, saved search runner, matched/missing skill breakdowns, safety disclaimers, and human override controls.
8. `RecruitmentCampaignPage.tsx` (`/crm/campaigns`) — Campaign builder, status transitions, and consent-filtered batch outreach.
9. `ReferralManagementPage.tsx` (`/crm/referrals`) — Employee referral submission form, status metrics, and confidentiality-masked referral table for standard members.
10. `RecruiterActivityDashboard.tsx` (`/crm/recruiter-activity`) — Assigned tasks, follow-up creation, completion tracking, and date-window filters.
11. `CandidatePrivacyCenter.tsx` (`/crm/privacy`) — Communication opt-in/Do-Not-Contact toggles, consent grant/withdrawal log, and data export/deletion requests.
12. `CRMAnalyticsDashboard.tsx` (`/crm/analytics`) — Real-time metrics covering sources, pools, top skills, delivery statuses, campaign conversions, consent withdrawals, and recruiter workloads.
