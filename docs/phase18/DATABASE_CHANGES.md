# Phase 18 Database Changes (`V13__phase18_workflow_operations.sql`)

Flyway migration `backend/src/main/resources/db/migration/V13__phase18_workflow_operations.sql` adds **15 tenant-scoped tables** without altering or duplicating existing Phase 9/12 `workflow_automations` or `workflow_executions` tables.

## Tables Added
1. `recruitment_workflows` — Workflow headers, slugs, status (`DRAFT`, `ACTIVE`, `INACTIVE`, `ARCHIVED`), active & published version pointers.
2. `workflow_versions` — Versioned immutable snapshots (`DRAFT`, `PUBLISHED`, `SUPERSEDED`), validation status, SHA-256 definition checksum.
3. `workflow_nodes` — Stage definitions (14 supported node types), UI coordinates, allowed role CSV, JSON condition arrays, SLA/timeout/retry settings.
4. `workflow_connections` — Directed graph edges (`source_node_key -> target_node_key`), transition labels, priority ordering.
5. `workflow_rules` — Event-driven automation rules (`trigger_event`, allowlisted `condition_field`/`condition_operator`/`condition_value`, safe `action_type`).
6. `workflow_runs` — Persistent workflow execution runs (`idempotency_key` unique constraint, pinned `workflow_version_id`, `lock_owner`, `locked_until`, `timeout_at`, `attempt_count`, `dead_letter_reason`).
7. `workflow_execution_steps` — Step-by-step execution timeline with `due_at`, `duration_ms`, attempt counter, input/output summaries, and errors.
8. `approval_workflows` — Reusable approval chain configs (`SINGLE_LEVEL`, `MULTI_LEVEL`, `SEQUENTIAL`) and ordered JSON level definitions.
9. `approval_requests` — Pending/in-review approval tickets linked optionally to `workflow_runs` and `candidate_applications`, tracking current level, role, delegate, and SLA deadline.
10. `approval_decisions` — Immutable per-level decision records (`APPROVED`, `REJECTED`, `DELEGATED`, mandatory `rejection_reason`).
11. `interview_assessment_assignments` — Tracks workflow-driven panel interviews and coding assessment assignments alongside feedback completion and SLA escalations.
12. `communication_templates` — Versioned templates (`IN_APP`, `EMAIL`) scoped per organization (`UNIQUE(organization_id, template_key, version)`).
13. `communication_deliveries` — Honest dispatch records (`DELIVERED_IN_APP`, `PROVIDER_NOT_CONFIGURED`, `FAILED`, `DELIVERED`) with attempt counts and provider error traces.
14. `escalation_policies` — Organization SLA deadlines (`STAGE_SLA`, `INTERVIEW_FEEDBACK`, `APPROVAL_SLA`, `ASSESSMENT_EVALUATION`).
15. `escalation_histories` & `workflow_audit_events` — Idempotent SLA breach history and dedicated Phase 18 security/operational audit trail.

## Tenant Isolation & Performance Indexes
Every table contains `organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE` alongside composite indexes on `(organization_id, status, created_at)`, `(organization_id, trigger_event, enabled)`, and `(organization_id, status, due_at)`.

## Default Seed Data
`V13` seeds Organization `#1` (`HireFlow Enterprise Demo`) with 1 active published engineering workflow (`standard-engineering-hiring` v1 with 8 connected stages), 1 automation rule, 2 approval chains, 3 SLA escalation policies, and 3 communication templates.
