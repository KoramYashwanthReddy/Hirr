# HirrApp Kafka Domain Event Contract Registry
## Canonical Registry of Asynchronous Domain Events, Topics, Schema Envelopes & Reliability Invariants

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** CONTRACT-REGISTRY-EVENT  
**Module:** 03 of 50 — API & Event Contract Registry  
**Status:** Canonical Reference  

---

## 1. Event Infrastructure & Envelope Standard

### 1.1 Canonical CloudEvents Envelope (`EventEnvelope<T>`)
All asynchronous domain events across HirrApp microservices follow the standard envelope implemented in [EventEnvelope.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/event/EventEnvelope.java):

```json
{
  "eventId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "eventType": "job.published",
  "eventVersion": 1,
  "occurredAt": "2026-10-24T12:00:00.000Z",
  "producer": "hyrrapp-job-service",
  "correlationId": "corr-8f92-1234",
  "causationId": "cmd-pub-job-901",
  "traceId": "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01",
  "tenantId": 105,
  "aggregateType": "JobPosting",
  "aggregateId": "1002",
  "metadata": {
    "environment": "production",
    "datacenter": "us-east-1"
  },
  "payload": { ... }
}
```

### 1.2 Guaranteed Reliability: Transactional Outbox & Inbox Pattern
1. **At-Least-Once Delivery Invariant:** Microservices NEVER publish directly to Kafka inside a Spring `@Transactional` database commit. Events are written to the service's local `outbox_events` table in the exact same ACID transaction as the business record.
2. **Asynchronous Polling & Publication:** The `OutboxEventPublisher` polls pending events via `SELECT ... FOR UPDATE SKIP LOCKED` and publishes to Kafka.
3. **Consumer Idempotency:** Consumers record processed `eventId` values in `consumer_inbox` within their local database transaction, guaranteeing exactly-once business side effects.

---

## 2. Existing Monolith In-Process Events (Baseline Discovery)

The monolith currently utilizes Spring in-memory `ApplicationEventPublisher`. These events do not cross process boundaries:

| Monolith Event Class | Producer Service | Trigger Workflow | Consumers in Monolith | Migration Action |
|---|---|---|---|---|
| `ApplicationCreatedEvent` | `JobApplicationServiceImpl` | Candidate submits job application | Email notifications, audit logger | Replace with Kafka `ApplicationSubmittedEvent` |
| `VerificationApprovedEvent` | `CompanyVerificationServiceImpl` | Admin approves business legal docs | Notification, company status updater | Replace with Kafka `CompanyVerifiedEvent` |
| `SubscriptionLifecycleEvent` | `CanonicalSubscriptionServiceImpl`| Company upgrades/cancels plan | Recruiter entitlement manager | Replace with Kafka `SubscriptionChangedEvent` |

---

## 3. Authoritative Kafka Domain Event Catalog

### 3.1 Job & Dynamic Form Events (`hyrrapp-job-service`)

| Event ID | Event Type (`eventType`) | Target Kafka Topic | Partition Key | Schema Ver | Aggregate | Key Payload Attributes | Consumer Domains |
|---|---|---|---|---|---|---|---|
| `EVT-JOB-001` | `job.created` | `hyrrapp.jobs.lifecycle.v1` | `jobId` | `1` | `JobPosting` | `jobId, companyId, title, status, recruiterId` | Audit, Analytics |
| `EVT-JOB-002` | `job.published` | `hyrrapp.jobs.lifecycle.v1` | `jobId` | `1` | `JobPosting` | `jobId, companyId, title, employmentType, location, salaryRange, skills, publishedAt` | Search, Recommendation, Notification, Billing |
| `EVT-JOB-003` | `job.closed` | `hyrrapp.jobs.lifecycle.v1` | `jobId` | `1` | `JobPosting` | `jobId, companyId, closedAt, reason` | Search, Recommendation, Application |
| `EVT-JOB-004` | `job.form.version.published` | `hyrrapp.jobs.forms.v1` | `formId` | `1` | `JobFormVersion` | `formId, versionNumber, jobId, companyId, publishedBy` | Application Service, Search Indexer |

---

### 3.2 Application Events (`hyrrapp-application-service`)

| Event ID | Event Type (`eventType`) | Target Kafka Topic | Partition Key | Schema Ver | Aggregate | Key Payload Attributes | Consumer Domains |
|---|---|---|---|---|---|---|---|
| `EVT-APP-001` | `application.submitted` | `hyrrapp.application.pipeline.v1` | `applicationId` | `1` | `JobApplication` | `applicationId, jobId, companyId, candidateUserId, formVersionId, submittedAt` | Notification, Recruiter Pipeline, Search, Analytics |
| `EVT-APP-002` | `application.stage.changed` | `hyrrapp.application.pipeline.v1` | `applicationId` | `1` | `JobApplication` | `applicationId, jobId, previousStage, newStage, updatedByUserId, notes` | Notification, Interview Service, Candidate Timeline |
| `EVT-APP-003` | `application.withdrawn` | `hyrrapp.application.pipeline.v1` | `applicationId` | `1` | `JobApplication` | `applicationId, candidateUserId, withdrawnAt` | Interview Service, Recruiter Pipeline |

---

### 3.3 Interview Events (`hyrrapp-interview-service`)

| Event ID | Event Type (`eventType`) | Target Kafka Topic | Partition Key | Schema Ver | Aggregate | Key Payload Attributes | Consumer Domains |
|---|---|---|---|---|---|---|---|
| `EVT-INT-001` | `interview.scheduled` | `hyrrapp.interview.lifecycle.v1` | `interviewId` | `1` | `Interview` | `interviewId, applicationId, candidateUserId, scheduledAt, meetingLink, interviewerUserIds` | Notification (Email/ICS), Application Service, Calendar |
| `EVT-INT-002` | `interview.rescheduled` | `hyrrapp.interview.lifecycle.v1` | `interviewId` | `1` | `Interview` | `interviewId, oldScheduledAt, newScheduledAt, reason` | Notification, Calendar |
| `EVT-INT-003` | `interview.feedback.submitted` | `hyrrapp.interview.feedback.v1` | `interviewId` | `1` | `InterviewFeedback` | `feedbackId, interviewId, reviewerUserId, recommendationScore, notes` | Application Service (Pipeline Evaluation), Recruiter |

---

### 3.4 Company & Organization Events (`hyrrapp-company-service`)

| Event ID | Event Type (`eventType`) | Target Kafka Topic | Partition Key | Schema Ver | Aggregate | Key Payload Attributes | Consumer Domains |
|---|---|---|---|---|---|---|---|
| `EVT-CMP-001` | `company.created` | `hyrrapp.company.lifecycle.v1` | `companyId` | `1` | `Company` | `companyId, legalName, ownerUserId, registeredAt` | Billing, Audit, Identity |
| `EVT-CMP-002` | `company.verified` | `hyrrapp.company.lifecycle.v1` | `companyId` | `1` | `Company` | `companyId, verifiedAt, verificationLevel, auditorUserId` | Job Service (Enable Public Postings), Billing |
| `EVT-CMP-003` | `company.member.invited` | `hyrrapp.company.members.v1` | `companyId` | `1` | `CompanyMember` | `membershipId, companyId, invitedEmail, assignedRole` | Notification (Invite Link), Identity |

---

### 3.5 Identity & Profile Events (`hyrrapp-identity-service` & `hyrrapp-profile-service`)

| Event ID | Event Type (`eventType`) | Target Kafka Topic | Partition Key | Schema Ver | Aggregate | Key Payload Attributes | Consumer Domains |
|---|---|---|---|---|---|---|---|
| `EVT-IAM-001` | `user.registered` | `hyrrapp.identity.lifecycle.v1` | `userId` | `1` | `User` | `userId, email, role, registeredAt` | Notification (Welcome/Verify), Profile Service |
| `EVT-PRF-001` | `profile.updated` | `hyrrapp.profile.lifecycle.v1` | `userId` | `1` | `UserProfile` | `userId, headline, skillsList, yearsExperience, city` | Recommendation Engine, Search Service (Talent Index) |

---

### 3.6 Commercial & Billing Events (`hyrrapp-billing-service`)

| Event ID | Event Type (`eventType`) | Target Kafka Topic | Partition Key | Schema Ver | Aggregate | Key Payload Attributes | Consumer Domains |
|---|---|---|---|---|---|---|---|
| `EVT-BIL-001` | `billing.subscription.created` | `hyrrapp.billing.events.v1` | `companyId` | `1` | `CompanySubscription` | `subscriptionId, companyId, planId, activeJobSlots, validUntil` | Job Service, Governance |
| `EVT-BIL-002` | `billing.entitlements.updated` | `hyrrapp.billing.events.v1` | `companyId` | `1` | `QuotaUsageLedger` | `companyId, maxActiveJobs, maxCandidateSearches, updatedAt` | Job Service, Recruiter Gateway Gate |
| `EVT-BIL-003` | `billing.invoice.paid` | `hyrrapp.billing.events.v1` | `companyId` | `1` | `PaymentInvoice` | `invoiceId, companyId, amountCents, currency, receiptUrl` | Notification (Tax Invoice Email) |

---

### 3.7 Governance & Audit Events (`hyrrapp-governance-service`)

| Event ID | Event Type (`eventType`) | Target Kafka Topic | Partition Key | Schema Ver | Aggregate | Key Payload Attributes | Consumer Domains |
|---|---|---|---|---|---|---|---|
| `EVT-GOV-001` | `governance.audit.recorded` | `hyrrapp.governance.audit.v1` | `entityId` | `1` | `AuditRecord` | `auditId, actorUserId, action, entityType, entityId, timestamp` | Compliance Archive, SIEM Ingestion |
| `EVT-GOV-002` | `governance.featureflag.updated` | `hyrrapp.governance.config.v1` | `flagKey` | `1` | `FeatureFlag` | `flagKey, enabled, targetSegments, updatedAt` | All Microservices (Config Cache Invalidation) |

---

## 4. Kafka Topic Configuration & Ordering Rationale

| Topic Name | Partitions | Replication Factor | Cleanup Policy | Min In-Sync Replicas | Ordering Rationale |
|---|---|---|---|---|---|
| `hyrrapp.jobs.lifecycle.v1` | 12 | 3 | `compact,delete` (7 days) | 2 | Keyed by `jobId`. Guarantees strict ordering of Job states (`DRAFT` -> `PUBLISHED` -> `CLOSED`). |
| `hyrrapp.jobs.forms.v1` | 6 | 3 | `compact` (Infinite) | 2 | Keyed by `formId`. Form schema versions must be preserved indefinitely. |
| `hyrrapp.application.pipeline.v1`| 24 | 3 | `delete` (30 days) | 2 | Keyed by `applicationId`. Preserves chronological candidate progression. |
| `hyrrapp.interview.lifecycle.v1` | 12 | 3 | `delete` (30 days) | 2 | Keyed by `interviewId`. Preserves schedule adjustments. |
| `hyrrapp.company.lifecycle.v1` | 6 | 3 | `compact,delete` | 2 | Keyed by `companyId`. Company status updates are sequential per tenant. |
| `hyrrapp.profile.lifecycle.v1` | 24 | 3 | `delete` (14 days) | 2 | Keyed by `userId`. Profile skill updates processed in order. |
| `hyrrapp.billing.events.v1` | 12 | 3 | `compact,delete` | 2 | Keyed by `companyId`. Financial entitlement mutations processed sequentially. |
| `hyrrapp.governance.audit.v1` | 24 | 3 | `delete` (365 days) | 2 | Keyed by `entityId`. High-throughput compliance audit log. |
