# Phase 18 API Reference (`/api/v1/workflows`)

All endpoints require valid Bearer JWT authentication (or scoped API credentials) and active organization membership validated on the backend via `TenantAccessService`. Mutating endpoints enforce `@PreAuthorize` roles (`ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, or `INTERVIEWER` for panel/assessment operations).

## 1. Workflow Builder & Rules
| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/api/v1/workflows` | List workflows (`?organizationId=&status=`) |
| `GET` | `/api/v1/workflows/{id}` | Get workflow summary, versions, nodes, connections, validation |
| `POST` | `/api/v1/workflows` | Create draft workflow (`DRAFT` v1) |
| `PUT` | `/api/v1/workflows/{id}/draft` | Save draft (forks new version if active version is published) |
| `POST` | `/api/v1/workflows/{id}/publish` | Validate DAG and publish immutable snapshot |
| `POST` | `/api/v1/workflows/{id}/duplicate` | Clone workflow stages and transitions into a new draft |
| `PUT` | `/api/v1/workflows/{id}/status` | Transition workflow status (`ACTIVE`, `INACTIVE`, `ARCHIVED`) |
| `POST` | `/api/v1/workflows/validate-preview` | Dry-run graph & condition validation |
| `GET` | `/api/v1/workflows/rules` | List organization event automation rules |
| `POST` | `/api/v1/workflows/rules` | Create automation rule (allowlisted conditions only) |
| `PUT` | `/api/v1/workflows/rules/{ruleId}/toggle` | Enable or pause automation rule |

## 2. Execution Engine
| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/api/v1/workflows/executions` | List execution runs (`?organizationId=&status=`) |
| `GET` | `/api/v1/workflows/executions/{id}` | Get execution details and ordered step timeline |
| `POST` | `/api/v1/workflows/executions/trigger` | Trigger pinned active workflow (`idempotencyKey` dedupe) |
| `POST` | `/api/v1/workflows/executions/{id}/retry` | Manually retry a `FAILED`, `TIMED_OUT`, or `DEAD_LETTER` run |
| `POST` | `/api/v1/workflows/executions/{id}/cancel` | Cancel an active or paused workflow execution |
| `POST` | `/api/v1/workflows/executions/{id}/manual-decision` | Record `PROCEED`, `HOLD`, or `REJECT` human decision |

## 3. Approval Workflows & Pending Requests
| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/api/v1/workflows/approval-chains` | List single/multi-level approval chain templates |
| `POST` | `/api/v1/workflows/approval-chains` | Create approval chain (`SINGLE_LEVEL`, `MULTI_LEVEL`, `SEQUENTIAL`) |
| `GET` | `/api/v1/workflows/approval-requests` | List approval requests (`?pendingOnly=true\|false`) |
| `POST` | `/api/v1/workflows/approval-requests` | Submit standalone approval request |
| `POST` | `/api/v1/workflows/approval-requests/{id}/decide` | Approve, Reject (requires reason), or Delegate (org member) |

## 4. Interview & Assessment Automation
| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/api/v1/workflows/operations/assignments` | List tracked interview panels and coding assessments |
| `POST` | `/api/v1/workflows/operations/availability` | Verify `interviewer_availability` and scheduled conflicts |
| `POST` | `/api/v1/workflows/operations/schedule-interview` | Create panel `Interview` + `InterviewParticipant` rows + SLA timer |
| `POST` | `/api/v1/workflows/operations/assign-assessment` | Assign existing `Assessment` + candidate notification + SLA timer |
| `POST` | `/api/v1/workflows/operations/assignments/{id}/refresh` | Sync completion/overdue state against feedback & submissions |

## 5. Communication Templates, SLA Escalation & Analytics
| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/api/v1/workflows/templates` | List versioned `IN_APP` and `EMAIL` communication templates |
| `POST` | `/api/v1/workflows/templates` | Save new template version (auto-increments version) |
| `POST` | `/api/v1/workflows/templates/{id}/preview` | Render HTML-escaped template variables |
| `POST` | `/api/v1/workflows/templates/dispatch` | Send `IN_APP` notification or verified SMTP `EMAIL` |
| `GET` | `/api/v1/workflows/deliveries` | List communication delivery logs & statuses |
| `POST` | `/api/v1/workflows/deliveries/{id}/retry` | Retry non-delivered message |
| `GET` | `/api/v1/workflows/escalations/policies` | List SLA escalation policies |
| `POST` | `/api/v1/workflows/escalations/policies` | Create SLA policy (`STAGE_SLA`, `INTERVIEW_FEEDBACK`, etc.) |
| `GET` | `/api/v1/workflows/escalations/history` | List SLA escalation history |
| `POST` | `/api/v1/workflows/escalations/sweep` | Execute immediate overdue SLA scan across org |
| `POST` | `/api/v1/workflows/escalations/{id}/resolve` | Mark escalation resolved |
| `GET` | `/api/v1/workflows/analytics` | Database-backed metrics, stage durations, bottlenecks |
| `GET` | `/api/v1/workflows/audit-events` | Phase 18 workflow security & operations audit trail |
