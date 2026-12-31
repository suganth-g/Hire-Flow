# Phase 19 Database Changes (`V14__phase19_talent_crm.sql`)

## Migration Summary
Flyway migration `backend/src/main/resources/db/migration/V14__phase19_talent_crm.sql` adds **19 tenant-scoped PostgreSQL tables** (all referencing `organizations(id)` with `ON DELETE CASCADE`) plus seed starter pools and an initial recruitment campaign for Organization `#1`.

## Tables Added
1. `candidate_crm_profiles`: Central candidate CRM record (`UNIQUE (organization_id, normalized_email)` prevents same-org duplicate profiles; indexed on `(organization_id, engagement_status, updated_at)`, `normalized_phone`, and `assigned_recruiter_email`).
2. `candidate_tags`: Normalized tag labels (`UNIQUE (candidate_profile_id, tag_name)`).
3. `candidate_notes`: Visibility-scoped recruiter notes linked to `candidate_crm_profiles`.
4. `candidate_activities`: Chronological log of calls, follow-ups, meetings, and interactions.
5. `candidate_relationships`: Explicit links from candidate profiles to jobs or other resources (`UNIQUE (candidate_profile_id, related_resource_type, related_resource_id)`).
6. `talent_pools`: Pool metadata, standard or custom categories (`is_custom_category`), visibility, and `allowed_roles`.
7. `talent_pool_memberships`: Candidate membership inside a pool (`UNIQUE (pool_id, candidate_profile_id)`) tracking `availability_note`, `interest_status`, and `last_engaged_at`.
8. `candidate_sources`: Multi-channel source attribution and `conversion_stage` (`SOURCED`, `APPLIED`, `INTERVIEWED`, `HIRED`).
9. `recruitment_campaigns`: Campaign configuration, target pools, associated jobs, assigned recruiters, and conversion counters.
10. `campaign_memberships`: Candidate outreach tracking within a campaign (`UNIQUE (campaign_id, candidate_profile_id)`).
11. `employee_referrals`: Internal referral submissions linked optionally to `users(id)`, `candidate_crm_profiles(id)`, and `job_postings(id)`.
12. `candidate_communication_preferences`: Per-candidate opt-in toggles (`email_opt_in`, `in_app_opt_in`, `campaign_opt_in`, `preferred_channel`, `do_not_contact`).
13. `candidate_consent_records`: Timestamped consent grant/withdrawal history across purposes (`RECRUITMENT_COMMUNICATION`, `TALENT_POOL_RETENTION`, `CAMPAIGN_OUTREACH`, `AI_MATCHING_ASSISTANCE`).
14. `candidate_privacy_requests`: Tracks `DATA_ACCESS`, `DATA_EXPORT`, and `DELETION` workflows including JSON export snapshots and completion timestamps.
15. `candidate_engagement_events`: Unified log of outbound attempts, `SUPPRESSED_BY_CONSENT` blocks, `PROVIDER_NOT_CONFIGURED` / `FAILED` statuses, and `RECORDED_MANUAL` replies.
16. `saved_talent_searches`: Persisted queries, skills CSV, minimum experience, location, target job/pool filters, and last execution stats.
17. `talent_rediscovery_results`: Evidence-backed match scores, `matched_skills_json`, `missing_skills_json`, `missing_info_note`, `evidence_explanation`, and recruiter override fields.
18. `crm_recruiter_tasks`: Recruiter follow-ups and reminders (`task_kind`, `priority`, `status`, `due_at`, `reminder_sent`).
19. `crm_audit_events`: Immutable per-tenant security/privacy/operation audit trail (`idx_crm_audit_org`).

## Compatibility Notes
- Verified against H2 `MODE=PostgreSQL` via Flyway alongside `V1`–`V13` (`V11`=Phase 13, `V12`=Phase 14, `V13`=Phase 18).
- Does not drop, alter, or migrate data out of existing `users`, `user_profiles`, `job_postings`, or `organizations` tables.
