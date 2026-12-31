# Phase 19 AI Talent Rediscovery & Responsible Matching Design

## 1. Architecture & Matching Pipeline
Implemented in `com.hireflow.crm.service.TalentRediscoveryService`:
- **Inputs Considered**:
  - Target `jobId` (verified to belong to the caller's organization), `requiredSkills`, `preferredSkills`, `query` free text, `minExperienceYears`, `location`, and optional `poolId`.
  - Candidate corpus built strictly from voluntarily supplied CRM fields: `skills`, `headline`, `workExperience`, `education`, `location`, `experienceYears`, and `availabilityStatus`.
- **Semantic Synonym Expansion**:
  - Domain keywords expand safely using curated technical synonym mappings (e.g., `backend` -> `java`, `spring boot`, `postgresql`, `microservices`, `rest`; `frontend` -> `react`, `typescript`, `javascript`, `css`, `tailwind`; `fullstack`, `ai`, `cloud`).
- **Explainable Scoring & Missing-Information Handling**:
  - Produces `matchedSkills`, `missingSkills`, `missingInfoNote`, and human-readable `evidenceExplanation` for every candidate.
  - Explicitly sets `missingInfoNote`: `"Candidate omitted optional skills/work-history text; missing data is NOT treated as negative suitability."` when optional fields are absent.

## 2. Hard AI Safety & Anti-Bias Safeguards
1. **Blocked Protected Characteristics**:
   - `CrmAuditAndScoringHelper.rejectProtectedAttributes` scans both `query` and `location` inputs and throws `400 Bad Request` while logging a `PROTECTED_ATTRIBUTE_SEARCH_BLOCKED` security audit event if protected terms (`race`, `religion`, `gender`, `sex`, `ethnicity`, `caste`, `marital status`, `pregnancy`, `disability`, `political affiliation`, `sexual orientation`, `national origin`, age comparisons) appear.
2. **No Automated Hiring or Rejection**:
   - Rediscovery results never modify application statuses or trigger rejections. Every explanation appends `"Human review required prior to any hiring action."`.
3. **Recruiter Override & Disregard Controls**:
   - Authorized recruiters/hiring managers can override or disregard any recommendation via `POST /api/v1/crm/rediscovery/results/{resultId}/override` (`ACTIVE`, `SHORTLISTED`, `DISREGARDED`, `OVERRIDDEN`), recording `overriddenByEmail` and `overrideNotes`.
4. **Relationship Engagement Score Separation**:
   - `CrmAuditAndScoringHelper.recomputeEngagementIndicator` calculates engagement activity separately and prefixes every summary with `"Engagement indicator only (not suitability): ..."` and freezes scoring without inactivity penalty whenever `doNotContact` is active.
5. **Central AI Auditability**:
   - Every rediscovery search records an execution entry via Phase 12's `AiOrchestrationService.executeTask(..., "TALENT_REDISCOVERY", "MATCH_EXPLAIN", ...)`.
