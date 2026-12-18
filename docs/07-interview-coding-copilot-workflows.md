# Interview AI, Coding Assistant, Autonomous Workflows & RAG Copilot

## 1. Interview Prep & Evidence Analysis (`/api/v1/ai/interviews/*`)

- **Preparation (`POST /interviews/preparation`)**: Builds customized technical, behavioral, system-design, and follow-up question guides that interviewers can edit (`PUT /interviews/preparation/{prepId}`).
- **Answer & Note Analysis (`POST /interviews/analysis`)**: Synthesizes recorded textual interview notes and responses into concept coverage, evidence citations, missing details, follow-ups, confidence indicator, and mandatory limitations disclosures (`Does NOT assess emotion, honesty, personality, or issue hiring decisions`). Supports human review via `PUT /interviews/analysis/{analysisId}/review`.

## 2. Coding Assessment AI Assistant (`/api/v1/ai/coding/*`)

- Assists evaluators with challenge drafts (`POST /coding/draft`) and provides complexity analysis & debugging hints (`POST /coding/assist`).
- **Hidden Test Protection**: Queries only `ProblemTestCase` rows marked `isPublic = true`, keeping hidden evaluation test cases and full solutions strictly protected.
- **Role Restrictions**: `INTERVIEWER_REPORT` mode requires evaluator/interviewer/recruiter/admin permissions (`403 Forbidden` for students).

## 3. Recruitment Workflow Automation (`/api/v1/ai/workflows/*`)

- Extends `workflow_automations` with trigger events (`STAGE_SHORTLISTED`, `ASSESSMENT_PASSED`, `INTERVIEW_SCHEDULED`), real side effects (`recruitment_tasks` creation, persistent user `Notification`), versioning, and toggle controls.
- **Safety Mechanisms**:
  - **Idempotency**: Duplicate `idempotencyKey` requests return the prior execution (`deduplicated = true`) without repeating actions.
  - **Loop Prevention**: Rejects executions exceeding `MAX_LOOP_DEPTH = 3` and logs `WORKFLOW_LOOP_PREVENTED`.
  - **Human Approval Gates**: Workflows configured with `requireHumanApproval = true` pause as `AWAITING_HUMAN_APPROVAL` until approved at `POST /workflows/executions/{executionId}/approve`.

## 4. Multi-Tenant RAG Copilot & Predictive Analytics

- **RAG Copilot (`/api/v1/ai/copilot/*`)**: Indexes organization-scoped `ai_knowledge_documents`, answers grounded queries with explicit citations, blocks prompt-injection attempts, and requires explicit confirmation (`POST /copilot/{conversationId}/confirm`) for communication or stage-change intents.
- **Predictive Analytics (`/api/v1/ai/analytics/predictive`)**: Computes transparent organizational funnel conversion, estimated time-to-hire, stage bottlenecks, and workload capacity using real SQL aggregates with explicit statistical limitations disclaimers.
