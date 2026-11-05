# Module 33 — Event Triggers & Supported Workflow Catalog

## 1. Overview
The Workflow Catalog (`WorkflowCatalog.java`) defines the authoritative registry of supported trigger events and executable action types across HirrApp.

## 2. Supported Event Triggers (`EventType`)
The workflow engine listens for the following transactional outbox events:

| Event Type | Emitted By | Payload Metadata | Business Use Case |
|---|---|---|---|
| `APPLICATION_CREATED` | Application Module | `applicationId`, `candidateId`, `jobId`, `companyId`, `matchScore`, `stage` | Initial application screening, auto-acknowledgement |
| `APPLICATION_STATUS_CHANGED` | Application Module | `applicationId`, `previousStatus`, `newStatus`, `stage`, `actor` | Stage-gate transitions, candidate alerts |
| `INTERVIEW_SCHEDULED` | Scheduling Module | `interviewId`, `candidateId`, `round`, `meetingMode`, `scheduledTime` | Interview reminders, calendar sync triggers |
| `INTERVIEW_COMPLETED` | Scheduling Module | `interviewId`, `interviewerId`, `round` | Prompting interviewers for immediate scorecard submission |
| `INTERVIEW_EVALUATION_SUBMITTED` | Evaluation Module | `interviewId`, `score`, `evaluationResult`, `recommendation` | Fast-tracking high-scoring candidates, auto-escalations |
| `OFFER_STATUS_CHANGED` | Offer Module | `offerId`, `candidateId`, `status`, `compensation` | Onboarding initiation, team notification |
| `RECOMMENDATION_GENERATED` | Recommendation Service | `recommendationId`, `candidateId`, `score`, `category` | Proactive talent rediscovery notification |
| `GOVERNANCE_FINDING_CREATED` | Governance Service | `findingId`, `severity`, `findingType`, `tenantId` | Auto-assigning remediation tasks to compliance teams |

## 3. Supported Action Types (`ActionType`)
| Action Type | Execution Target | Side Effect Guard in Dry-Run |
|---|---|---|
| `CREATE_NOTIFICATION` | Notification Service | Suppressed (Recorded in dry-run breakdown) |
| `SEND_EMAIL` | Email Delivery Service | Suppressed (Zero emails transmitted) |
| `UPDATE_APPLICATION_STATUS` | Application Lifecycle Engine | Suppressed (Zero stage mutations committed) |
| `ASSIGN_TASK` | Collaboration Module | Suppressed (Zero tasks created) |
| `REQUEST_RECOMMENDATION` | Recommendation Service | Suppressed (Zero recommendation requests queued) |
| `RECORD_GOVERNANCE_TASK` | Governance Module | Suppressed (Zero compliance tickets generated) |
| `SCHEDULE_INTERVIEW_REMINDER` | Background Job Service | Suppressed (Zero scheduled jobs created) |

## 4. Unsupported Action Rejection
To prevent arbitrary code execution, security vulnerabilities, and unpredictable network calls:
- Arbitrary HTTP Webhooks are disabled by default (`SYNC_CALENDAR` and custom shell commands are rejected).
- Any attempt to configure an unsupported action type is rejected with HTTP 400 Bad Request by `WorkflowService.validate(...)`.

