# Phase 18 Workflow Execution Engine & DAG Specification

## 1. Visual Workflow Node Types
Supported `ALLOWED_NODE_TYPES` in `WorkflowGovernanceService`:
`START`, `APPLICATION_RECEIVED`, `RESUME_REVIEW`, `ELIGIBILITY_CHECK`, `RECRUITER_SCREENING`, `CODING_ASSESSMENT`, `TECHNICAL_INTERVIEW`, `HR_INTERVIEW`, `HIRING_MANAGER_REVIEW`, `APPROVAL`, `OFFER_PREPARATION`, `MANUAL_DECISION`, `NOTIFICATION`, `END`.

## 2. Graph Validation Rules (`WorkflowBuilderService.validateGraph`)
Before publishing a workflow version (`POST /api/v1/workflows/{id}/publish`):
1. Must contain at least one `END` node and exactly one `START` node.
2. Every node must have a unique non-blank `nodeKey` and a valid node type.
3. No self-loops (`sourceNodeKey == targetNodeKey`) or references to missing node keys.
4. BFS reachability from `START` verifies zero unreachable orphan nodes and at least one path to `END`.
5. Computes SHA-256 checksum across ordered nodes and transitions (`definitionChecksum`).

## 3. Immutable Versioning & Execution Consistency
- Editing a `PUBLISHED` workflow via `PUT /api/v1/workflows/{id}/draft` automatically creates a new `DRAFT` version (`versionNumber + 1`), keeping published version snapshots immutable.
- Every `WorkflowExecutionRecord` records `workflowVersionId` and `versionNumber` at launch time. In-flight executions continue strictly on that pinned version even if a newer version is published concurrently.

## 4. Execution State Machine
`RUNNING` -> pauses cleanly at:
- `WAITING_APPROVAL`: Spawns a database-backed `ApprovalRequest` linked via `executionId`. Completing all sequential approval levels publishes `ApprovalCompletedEvent`, automatically resuming the execution cleanly.
- `WAITING_MANUAL_DECISION`: Requires explicit human operator submission (`POST /api/v1/workflows/executions/{id}/manual-decision` with `PROCEED`, `HOLD`, or `REJECT`).
- `FAILED` / `TIMED_OUT` / `DEAD_LETTER`: Tracks `attemptCount`, `maxAttempts` (default `3`), `nextRetryAt`, and `deadLetterReason`. Authorized operators may manually retry (`POST /api/v1/workflows/executions/{id}/retry`) or cancel (`POST /api/v1/workflows/executions/{id}/cancel`).
- `COMPLETED` / `CANCELLED`: Terminal states releasing locks (`lockOwner = null`, `lockedUntil = null`).

## 5. Idempotency & Duplicate Event Protection
- Triggers normalize `idempotencyKey` scoped per tenant (`"{organizationId}:{key}"`).
- Unique constraint on `workflow_runs.idempotency_key` + pre-check returns the existing `ExecutionDto` with `deduplicated: true` without duplicating steps, tasks, notifications, or approval requests.

## 6. Automated SLA Escalation Sweep
- `SlaEscalationService.scheduledSlaSweep()` runs on a 5-minute delay (`300000ms`), and administrators can run on-demand sweeps via `POST /api/v1/workflows/escalations/sweep`.
- Detects overdue `WorkflowExecutionStep`, `ApprovalRequest`, and `InterviewAssessmentAssignment` records past `dueAt`, dispatching idempotent `EscalationHistory` entries and `NotificationService` alerts.
