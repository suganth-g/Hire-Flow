# Phase 19 Privacy, Consent, and Multi-Tenant Security Controls

## 1. Strict Tenant Isolation
- Every Phase 19 table carries a non-null `organization_id` foreign key and composite indexes leading with `organization_id`.
- Every service method resolves the active organization via `TenantAccessService.resolveOrganization(actor, req.organizationId())` instead of trusting arbitrary cross-tenant IDs.
- Repositories enforce tenant boundaries on lookup (`findByIdAndOrganizationId`, `findByOrganizationIdAndPoolIdOrderByCreatedAtDesc`, etc.), returning HTTP `403 Forbidden` or `404 ResourceNotFound` when attempting cross-organization job linking, candidate profile reads, talent pool assignment, or rediscovery searches.

## 2. Role-Based Access Control (RBAC)
- Backend `@PreAuthorize` + service-level `tenantAccess.requireOrgRole` enforce write/admin permissions (`ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `ADMIN`) across candidate mutations, outreach, consent administration, campaign dispatch, and privacy requests.
- **Employee Referral Confidentiality**:
  - Standard authenticated organization members may submit referrals (`POST /api/v1/crm/referrals`) and view referral tracking progress (`GET /api/v1/crm/referrals`).
  - For non-recruiter/non-admin callers, `CampaignReferralAnalyticsService.toReferralDto` masks candidate email addresses (`a***@example.com`), omits internal `candidateProfileId` and `assignedRecruiterEmail`, and replaces internal recruiter notes with `"[Confidential evaluation & notes protected]"` (`confidentialDetailsMasked=true`).

## 3. Consent Enforcement & Outreach Suppression
- `EngagementAndPrivacyService.recordConsent` tracks `RECRUITMENT_COMMUNICATION`, `TALENT_POOL_RETENTION`, `CAMPAIGN_OUTREACH`, and `AI_MATCHING_ASSISTANCE` with UTC timestamps and `withdrawnAt`.
- **Automatic Suppression Synchronization**:
  - Withdrawing `CAMPAIGN_OUTREACH` immediately sets `campaignOptIn = false`.
  - Withdrawing `RECRUITMENT_COMMUNICATION` immediately disables `emailOptIn`, `inAppOptIn`, and `campaignOptIn`, and enables `doNotContact = true`.
- **Outbound Gate (`checkSuppressionReason`)**:
  - Checked by both direct 1:1 outreach (`/engagement/send`) and batch campaign dispatch (`/campaigns/{id}/outreach`).
  - Blocked messages persist as `SUPPRESSED_BY_CONSENT` in `candidate_engagement_events` and emit `OUTREACH_SUPPRESSED_CONSENT` in `crm_audit_events`.

## 4. Data Access, Export, and Deletion Requests
- `DATA_ACCESS` and `DATA_EXPORT`: Generates a JSON snapshot containing profile fields, tags, note count, and consent count, marking the request `COMPLETED`.
- `DELETION`: Integrates with Phase 11 `OrganizationRetentionSettingRepository`. If `legalHoldEnabled == true`, deletion is deferred (`status = OPEN`, `"Deletion deferred: organization legal hold is active."`); otherwise PII fields (`phone`, `normalizedPhone`, `headline`, `workExperience`, `education`) are redacted and the profile is archived.
- **Disclaimer**: Technical privacy workflows do not by themselves constitute formal legal certification across GDPR/CCPA/DPDP jurisdictions; customers must validate legal retention and notice requirements with counsel.

## 5. Honest Provider Reporting & Input Hygiene
- Email outreach when `APP_MAIL_ENABLED=false` (default local/staging) records `PROVIDER_NOT_CONFIGURED` rather than fabricating delivery.
- `CrmAuditAndScoringHelper` blocks `<script`, `javascript:`, `onerror=`, `onload=`, and `${` expressions across notes, outreach messages, referrals, and campaign text.
