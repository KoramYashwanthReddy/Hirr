# HirrApp Module 08 — Recruitment Event Schema Catalog

**Document Reference:** `docs/architecture/recruitment/module-08/module-08-recruitment-event-schema-catalog.md`  
**Module ID:** Module 08  
**Module Name:** Recruitment API Contracts, Event Schemas & Frontend Integration Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal API Architect & Systems Integration Lead  

---

## 1. CloudEvents 1.0 Envelope Specification

All recruitment domain events published via the transactional outbox (`outbox_events` table) or broadcast across asynchronous message buses (Kafka / Redis Streams) must strictly adhere to the CNCF CloudEvents 1.0 specification.

```json
{
  "specversion": "1.0",
  "id": "evt-7f8d9b1a-2c3d-4e5f-6a7b-8c9d0e1f2a3b",
  "source": "https://services.hyrrapp.com/recruitment/application-service",
  "type": "recruitment.application.stage_changed.v1",
  "subject": "application/1042",
  "time": "2026-10-29T11:45:00.540Z",
  "datacontenttype": "application/json",
  "correlationid": "corr-8f3a9b21-4d1e",
  "partitionkey": "app-1042",
  "data": {}
}
```

### Envelope Attributes
| Attribute | Type | Description |
| :--- | :--- | :--- |
| `specversion` | String | Fixed `"1.0"`. |
| `id` | String (UUID) | Unique event identifier for at-least-once deduplication. |
| `source` | URI | Canonical URI of the producing service instance. |
| `type` | String | Dot-separated hierarchical event type (e.g., `recruitment.<domain>.<action>.<version>`). |
| `subject` | String | Entity resource identifier (`application/1042`, `interview/508`, `offer/99`). |
| `time` | ISO-8601 UTC | Exact timestamp of event occurrence. |
| `correlationid` | String | Request correlation ID for end-to-end tracing. |
| `partitionkey` | String | Sharding/ordering key (guarantees in-order processing per entity). |
| `data` | Object | Strongly typed event payload schema. |

---

## 2. PII & Confidential Data Masking Rules

To ensure strict compliance with GDPR, CCPA, and enterprise SOC-2 data isolation:
1. **Salary & Compensation:** Raw salary numbers and equity grants are strictly forbidden in general broadcast events (`ApplicationStageChanged`, `CandidateHired`). They are confined exclusively to secure `recruitment.offer.*` topics readable only by authorized payroll/compensation services.
2. **Candidate PII:** Email addresses, phone numbers, and physical addresses must be omitted from event payloads. Consumers retrieve PII via authenticated, permission-checked REST calls using `candidateId`.
3. **Interviewer Notes & Scorecards:** Raw qualitative scorecard text is omitted from pipeline event streams to maintain blind review integrity.

---

## 3. Canonical Recruitment Event Schemas

### Event 01: `recruitment.application.submitted.v1`
- **Producer:** Application Ingestion Subsystem
- **Consumers:** Screening Service, Notification Service, Analytics Subsystem, Audit Service
- **Partition Key:** `applicationId`
- **Data Payload Schema:**
```json
{
  "applicationId": 1042,
  "applicationNumber": "APP-2026-001042",
  "jobId": 45,
  "companyId": 12,
  "candidateId": 8901,
  "submittedAt": "2026-10-29T11:30:00.000Z",
  "source": "DIRECT_CAREERS_PORTAL",
  "hasScreeningAnswers": true
}
```

### Event 02: `recruitment.application.stage_changed.v1`
- **Producer:** Application Lifecycle Engine
- **Consumers:** Notification Service, Recruiter Workspace, Analytics Subsystem
- **Partition Key:** `applicationId`
- **Data Payload Schema:**
```json
{
  "applicationId": 1042,
  "jobId": 45,
  "companyId": 12,
  "candidateId": 8901,
  "previousStatus": "SCREENING",
  "newStatus": "INTERVIEWING",
  "previousStage": "SCREENING_PASSED",
  "newStage": "TECHNICAL_ROUND_1",
  "reason": "Passed automated technical screening rubric",
  "actorUserId": 302,
  "actorRole": "RECRUITER",
  "entityVersion": 4,
  "transitionedAt": "2026-10-29T11:45:00.000Z"
}
```

### Event 03: `recruitment.application.withdrawn.v1`
- **Producer:** Application Lifecycle Engine
- **Consumers:** Notification Service, Calendar/Interview Service (cancels pending rounds), Recruiter Workspace
- **Partition Key:** `applicationId`
- **Data Payload Schema:**
```json
{
  "applicationId": 1042,
  "jobId": 45,
  "companyId": 12,
  "candidateId": 8901,
  "reasonCode": "ACCEPTED_ANOTHER_OFFER",
  "entityVersion": 5,
  "withdrawnAt": "2026-10-29T12:00:00.000Z"
}
```

### Event 04: `recruitment.application.archived.v1`
- **Producer:** Retention & Archival Subsystem
- **Consumers:** Search Indexer, Analytics Subsystem
- **Partition Key:** `applicationId`
- **Data Payload Schema:**
```json
{
  "applicationId": 1042,
  "companyId": 12,
  "archiveReason": "RETENTION_POLICY_EXPIRATION",
  "archivedAt": "2026-10-29T12:10:00.000Z"
}
```

### Event 05: `recruitment.screening.criteria_updated.v1`
- **Producer:** Screening Subsystem
- **Consumers:** Screening Assessment Engine, Recruiter Workspace
- **Partition Key:** `jobId`
- **Data Payload Schema:**
```json
{
  "criteriaId": 78,
  "jobId": 45,
  "companyId": 12,
  "versionNumber": 2,
  "minPassingScore": 80,
  "updatedByUserId": 302,
  "updatedAt": "2026-10-29T10:00:00.000Z"
}
```

### Event 06: `recruitment.screening.assessment_completed.v1`
- **Producer:** Screening Subsystem
- **Consumers:** Application Lifecycle Engine, Recruiter Notification
- **Partition Key:** `applicationId`
- **Data Payload Schema:**
```json
{
  "assessmentId": 501,
  "applicationId": 1042,
  "jobId": 45,
  "companyId": 12,
  "percentageScore": 88,
  "passedRequiredCriteria": true,
  "recommendation": "ADVANCE_TO_INTERVIEW",
  "assessedAt": "2026-10-29T11:35:00.000Z"
}
```

### Event 07: `recruitment.interview.scheduled.v1`
- **Producer:** Interview Coordination Subsystem
- **Consumers:** Calendar Sync Service, Email/Notification Service, Interviewer Workspace
- **Partition Key:** `applicationId`
- **Data Payload Schema:**
```json
{
  "interviewId": 602,
  "applicationId": 1042,
  "companyId": 12,
  "candidateId": 8901,
  "round": "TECHNICAL_ROUND_1",
  "startTime": "2026-10-31T14:00:00.000Z",
  "endTime": "2026-10-31T15:00:00.000Z",
  "meetingType": "GOOGLE_MEET",
  "interviewerUserIds": [108, 109],
  "scheduledByUserId": 302
}
```

### Event 08: `recruitment.interview.rescheduled.v1`
- **Producer:** Interview Coordination Subsystem
- **Consumers:** Calendar Sync Service, Email/Notification Service, Interviewer Workspace
- **Partition Key:** `applicationId`
- **Data Payload Schema:**
```json
{
  "interviewId": 602,
  "applicationId": 1042,
  "companyId": 12,
  "previousStartTime": "2026-10-31T14:00:00.000Z",
  "newStartTime": "2026-11-01T15:00:00.000Z",
  "newEndTime": "2026-11-01T16:00:00.000Z",
  "rescheduleReason": "Candidate requested alternative slot"
}
```

### Event 09: `recruitment.interview.cancelled.v1`
- **Producer:** Interview Coordination Subsystem
- **Consumers:** Calendar Sync Service, Notification Service
- **Partition Key:** `applicationId`
- **Data Payload Schema:**
```json
{
  "interviewId": 602,
  "applicationId": 1042,
  "companyId": 12,
  "cancellationReason": "Candidate accepted another position",
  "cancelledAt": "2026-10-29T13:00:00.000Z"
}
```

### Event 10: `recruitment.interview.completed.v1`
- **Producer:** Interview Coordination Subsystem
- **Consumers:** Task Dispatcher (creates Scorecard task), SLA Monitor
- **Partition Key:** `interviewId`
- **Data Payload Schema:**
```json
{
  "interviewId": 602,
  "applicationId": 1042,
  "companyId": 12,
  "completedAt": "2026-10-31T15:00:00.000Z",
  "scorecardDueAt": "2026-11-01T15:00:00.000Z"
}
```

### Event 11: `recruitment.evaluation.scorecard_submitted.v1`
- **Producer:** Evaluation Subsystem
- **Consumers:** Hiring Decision Engine, Recruiter Pipeline, SLA Monitor
- **Partition Key:** `applicationId`
- **Data Payload Schema:**
```json
{
  "scorecardId": 912,
  "interviewId": 602,
  "applicationId": 1042,
  "companyId": 12,
  "interviewerUserId": 108,
  "recommendation": "STRONG_YES",
  "overallScore": 4.8,
  "submittedAt": "2026-10-31T16:30:00.000Z"
}
```

### Event 12: `recruitment.decision.recorded.v1`
- **Producer:** Hiring Collaboration Subsystem
- **Consumers:** Approval Workflow Service, Recruiter Notification
- **Partition Key:** `applicationId`
- **Data Payload Schema:**
```json
{
  "decisionId": 401,
  "applicationId": 1042,
  "companyId": 12,
  "decisionStatus": "PENDING_APPROVAL",
  "recommendedOutcome": "PROCEED_TO_OFFER",
  "hiringManagerUserId": 204,
  "recordedAt": "2026-10-31T17:00:00.000Z"
}
```

### Event 13: `recruitment.decision.approved.v1`
- **Producer:** Hiring Collaboration Subsystem
- **Consumers:** Offer Management Subsystem, Application Lifecycle Engine
- **Partition Key:** `applicationId`
- **Data Payload Schema:**
```json
{
  "decisionId": 401,
  "applicationId": 1042,
  "companyId": 12,
  "approvedByUserId": 101,
  "approvedAt": "2026-10-31T18:00:00.000Z"
}
```

### Event 14: `recruitment.offer.drafted.v1`
- **Producer:** Offer Management Subsystem
- **Consumers:** Finance Approval Subsystem, Audit Service
- **Partition Key:** `applicationId`
- **Data Payload Schema:**
```json
{
  "offerId": 77,
  "applicationId": 1042,
  "companyId": 12,
  "status": "DRAFT",
  "draftedByUserId": 302,
  "draftedAt": "2026-11-01T09:00:00.000Z"
}
```

### Event 15: `recruitment.offer.extended.v1`
- **Producer:** Offer Management Subsystem
- **Consumers:** Candidate Notification Service, Recruiter Workspace, Application Lifecycle
- **Partition Key:** `applicationId`
- **Data Payload Schema:**
```json
{
  "offerId": 77,
  "applicationId": 1042,
  "companyId": 12,
  "candidateId": 8901,
  "status": "EXTENDED",
  "expiryDate": "2026-11-08",
  "extendedAt": "2026-11-01T11:00:00.000Z"
}
```

### Event 16: `recruitment.offer.accepted.v1`
- **Producer:** Offer Management Subsystem
- **Consumers:** Pre-Hire Verification Subsystem, Onboarding Service, Application Lifecycle (`HIRED`)
- **Partition Key:** `applicationId`
- **Data Payload Schema:**
```json
{
  "offerId": 77,
  "applicationId": 1042,
  "companyId": 12,
  "candidateId": 8901,
  "status": "ACCEPTED",
  "acceptedAt": "2026-11-03T14:20:00.000Z"
}
```

---

**Next Artifact:** `module-08-event-reliability-and-evolution-strategy.md`

