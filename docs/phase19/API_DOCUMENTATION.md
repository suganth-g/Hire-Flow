# Phase 19 REST API Reference

Base URL: `/api/v1/crm` (rate-limited under bucket `"crm"`; all endpoints wrap payloads in `ApiResponse<T>`).

## 1. Candidate CRM
| Method | Endpoint | Roles Allowed | Purpose |
|---|---|---|---|
| GET | `/candidates` | Any CRM Org Member | Paginated list with `search`, `status`, `source`, `page`, `size`, `sortDir` |
| POST | `/candidates` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Create CRM profile (blocks duplicate normalized email per org) |
| GET | `/candidates/{id}` | Any CRM Org Member | Full detail: profile, tags, notes, activities, links, pools, consent, prefs |
| PUT | `/candidates/{id}` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Update profile fields, recruiter assignment, skills, headline, availability |
| POST | `/candidates/{id}/archive` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Archive candidate profile (`engagementStatus=ARCHIVED`) |
| POST | `/candidates/{id}/restore` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Restore archived candidate profile |
| POST | `/candidates/{id}/tags` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Add normalized tag |
| POST | `/candidates/{id}/notes` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Add recruiter/team note |
| POST | `/candidates/{id}/activities` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Record call/follow-up/meeting activity |
| POST | `/candidates/{id}/link-job` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Link candidate profile to an organization job posting |

## 2. Talent Pools & Sourcing
| Method | Endpoint | Roles Allowed | Purpose |
|---|---|---|---|
| GET | `/pools` | Any CRM Org Member | List pools (`search`, `category`) |
| POST | `/pools` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Create pool (standard or custom category) |
| PUT | `/pools/{poolId}` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Update pool metadata/visibility |
| POST | `/pools/{poolId}/archive` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Archive pool |
| GET | `/pools/{poolId}` | Any CRM Org Member | Pool summary + member list |
| POST | `/pools/{poolId}/members` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Bulk-assign candidates with availability & interest note |
| DELETE | `/pools/{poolId}/members/{candidateProfileId}` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Remove candidate from pool |
| GET | `/sources` | Any CRM Org Member | List candidate source attribution records |
| POST | `/sources` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Attribute source / campaign / referrer / stage |
| GET | `/sources/performance` | Any CRM Org Member | Source-to-application / interview / hire funnel metrics |

## 3. Engagement, Consent & Privacy
| Method | Endpoint | Roles Allowed | Purpose |
|---|---|---|---|
| GET | `/engagement/timeline` | Any CRM Org Member | Fetch outreach & interaction timeline |
| POST | `/engagement/send` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Dispatch outreach with consent suppression + SMTP readiness check |
| POST | `/engagement/manual` | `CRM_ROLES` (+ `INTERVIEWER`) | Record manual inbound/outbound interaction (`RECORDED_MANUAL`) |
| PUT | `/privacy/candidates/{candidateProfileId}/preferences` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Update opt-in flags, preferred channel, `doNotContact` |
| POST | `/privacy/consents` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Grant or withdraw consent (propagates suppression automatically) |
| GET | `/privacy/requests` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | List privacy access/export/deletion requests |
| POST | `/privacy/requests` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Process `DATA_ACCESS`, `DATA_EXPORT`, or legal-hold-checked `DELETION` |

## 4. Talent Rediscovery
| Method | Endpoint | Roles Allowed | Purpose |
|---|---|---|---|
| POST | `/rediscovery/search` | `CRM_ROLES` | Semantic job/pool rediscovery with optional `saveSearch` |
| POST | `/rediscovery/results/{resultId}/override` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Recruiter override/disregard (`ACTIVE`, `SHORTLISTED`, `DISREGARDED`, `OVERRIDDEN`) |
| GET | `/rediscovery/saved-searches` | Any CRM Org Member | List saved rediscovery queries |
| POST | `/rediscovery/saved-searches/{id}/rerun` | `CRM_ROLES` | Re-execute saved rediscovery search |

## 5. Campaigns, Referrals, Tasks & Analytics
| Method | Endpoint | Roles Allowed | Purpose |
|---|---|---|---|
| GET / POST | `/campaigns` | Read: CRM Member / Write: Edit Roles | List or create recruitment campaigns |
| PUT | `/campaigns/{id}/status` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Transition campaign (`DRAFT`, `ACTIVE`, `PAUSED`, `COMPLETED`, `ARCHIVED`) |
| POST | `/campaigns/{id}/outreach` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Enroll & contact opted-in candidates with suppression breakdown |
| GET / POST | `/referrals` | Authenticated Org Member | Referrals dashboard (masks confidential data from non-recruiters) & submit referral |
| PUT | `/referrals/{id}/status` | `ADMIN`, `ORG_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | Update referral stage & assigned recruiter |
| GET / POST | `/tasks`, POST `/tasks/{id}/complete` | CRM Member / Task Edit Roles | List, create, and complete follow-up tasks |
| GET | `/analytics` | Any CRM Org Member | Consolidated DB-backed CRM metrics & funnel analytics |
| GET | `/audit-events` | Any CRM Org Member | Latest 100 CRM security/privacy/operation audit logs |
