# HirrApp — Module 05 Deliverable E: Domain Integration & Event Architecture

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 05 — Recruitment Domain Model, Service Boundaries & Data Ownership Architecture
- **Deliverable:** Deliverable E — Domain Integration & Event Architecture
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Roles:** Principal Software Architect, Event-Driven Architecture Lead, DevSecOps Specialist
- **Status:** APPROVED / CANONICAL EVENT BASELINE

### Executive Overview
This document specifies the event-driven architecture and inter-domain messaging contracts governing the recruitment lifecycle in HirrApp. To eliminate dual-write hazards and cross-domain coupling, all domain side-effects are communicated through asynchronous domain events published via the centralized `TransactionalOutboxService`. 

Every event contract defines an authoritative producer, interested consumers, idempotent deduplication keys, schema versioning, ordering guarantees, and strict sensitive-data redaction rules.

---

## 2. Event Envelope & Security Governance

Every recruitment domain event adheres to a standardized JSON event envelope:

```json
{
  "eventId": "evt_9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
  "eventType": "RECRUITMENT.APPLICATION.SUBMITTED",
  "eventVersion": 1,
  "aggregateType": "JobApplication",
  "aggregateId": "10482",
  "companyId": 42,
  "occurredAt": "2026-10-29T10:15:30.450Z",
  "correlationId": "corr_c8a7b9e0-1234-5678-9abc-def012345678",
  "causationId": "req_5f4e3d2c-8765-4321-fedc-ba9876543210",
  "payload": { ... }
}
```

### Sensitive Data Redaction Guidelines
1. **Zero Raw PII in Event Payloads:** Candidate email, personal phone numbers, and physical addresses must NOT be published in event payloads. Events carry entity IDs (`candidateId`, `applicationId`), allowing consumers to query authoritative services with appropriate tenant authorization.
2. **Compensation Masking:** Events like `OfferCreated` or `OfferAccepted` must not expose raw salary figures in common broadcast topics. Sensitive compensation fields are either omitted or published to access-restricted private topics.

---

## 3. Master Domain Event Catalog

| Event Name | Authoritative Producer | Interested Consumers | Deduplication Key | Ordering Requirement | Sensitive Data Restriction |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`ApplicationSubmitted`** | `application` | `notification`, `recruiter`, `analytics` | `idempotencyKey` | Partition by `jobId` | Omit candidate phone/address; include `applicationId`, `candidateId`, `jobId` |
| **`ApplicationWithdrawn`** | `application` | `interview` (cancel slots), `notification`, `analytics` | `appId_withdrawnAt` | Partition by `applicationId` | Standard redaction |
| **`ApplicationStageChanged`**| `application` | `notification`, `analytics`, `websocket` | `appId_targetStage_ver` | Partition by `applicationId` | Omit reviewer notes; include `fromStageId`, `toStageId` |
| **`ScreeningCompleted`** | `recruitment` | `application` (advance), `analytics` | `criteriaId_appId_v1` | Partition by `applicationId` | Exclude raw test answers |
| **`InterviewScheduled`** | `interview` | `calendar` (sync API), `notification` (invite), `analytics` | `interviewId_schedule_v1`| Partition by `interviewerId`| Omit private interview notes; include timeslot and meeting link |
| **`InterviewRescheduled`** | `interview` | `calendar`, `notification` | `interviewId_resched_vN` | Partition by `interviewerId`| Include updated slot and change reason |
| **`InterviewCancelled`** | `interview` | `calendar` (void invite), `notification` | `interviewId_cancelled` | Partition by `interviewerId`| Release calendar slot |
| **`ScorecardSubmitted`** | `interview` | `recruitment` (Hiring Decision), `analytics` | `evalId_lockedAt` | Partition by `applicationId` | **STRICT CONFIDENTIALITY:** Evaluation text is private to committee |
| **`HiringDecisionRecorded`**| `recruitment` | `application` (advance to Offer), `analytics` | `decisionId_appId` | Partition by `applicationId` | Omit salary recommendations from broadcast payload |
| **`OfferCreated`** | `offer` | `notification` (approver), `audit` | `offerId_version_1` | Partition by `applicationId` | **STRICT COMP:** Redact salary/equity from general logs |
| **`OfferDelivered`** | `offer` | `notification` (candidate email), `application` | `offerId_deliveredAt` | Partition by `applicationId` | Include secure token reference for candidate portal |
| **`OfferAccepted`** | `offer` | `prehire` (start checks), `application`, `analytics` | `offerId_acceptedAt` | Partition by `applicationId` | Digital signature metadata included |
| **`OfferExpired`** | `offer` | `application` (void offer), `notification` | `offerId_expiredAt` | Partition by `applicationId` | Void candidate acceptance token |
| **`PreHireCleared`** | `prehire` | `application` (unblock HIRED), `recruitment` | `prehireId_clearedAt` | Partition by `applicationId` | Omit background vendor case notes |
| **`CandidateHired`** | `application` | `jobs` (decrement openings), `notification`, `analytics` | `appId_hiredAt` | Partition by `jobId` | Formal hiring confirmation event |
| **`EntitlementChanged`** | `billing` / `company`| `gateway`, `recruitment` controllers | `tenantId_planVersion` | Partition by `companyId` | Company entitlement plan update |

---

## 4. Inter-Domain Event Interaction Flows

### 4.1 Flow: Offer Acceptance to Final Hire

```mermaid
sequenceDiagram
    autonumber
    actor Candidate as Candidate
    participant OfferDomain as Offer Management
    participant Outbox as TransactionalOutboxService
    participant PreHireDomain as Pre-Hire Verification
    participant AppDomain as Application Lifecycle
    participant JobsDomain as Jobs & Requisitions

    Candidate->>OfferDomain: POST /api/offers/{id}/accept
    OfferDomain->>OfferDomain: Update status = ACCEPTED
    OfferDomain->>Outbox: Publish OfferAcceptedEvent
    Outbox-->>PreHireDomain: Consume OfferAcceptedEvent
    PreHireDomain->>PreHireDomain: Initialize Background Checks (PENDING)
    Note over PreHireDomain: External background check succeeds
    PreHireDomain->>PreHireDomain: Update status = CLEARED
    PreHireDomain->>Outbox: Publish PreHireClearedEvent
    Outbox-->>AppDomain: Consume PreHireClearedEvent
    AppDomain->>AppDomain: Verify Invariants & Set status = HIRED (REC-005)
    AppDomain->>Outbox: Publish CandidateHiredEvent
    Outbox-->>JobsDomain: Consume CandidateHiredEvent
    JobsDomain->>JobsDomain: Decrement openings_count (Close if 0)
```

---

## 5. Failure Handling, Idempotency & Recovery

1. **Transactional Outbox Publishing:** All events are inserted into `outbox_events` in the same database transaction as the primary aggregate mutation. If the application terminates abruptly, the event is guaranteed to exist in PostgreSQL.
2. **Deduplication Ledger:** Downstream event consumers leverage `OutboxConsumerDeduplicationService` (`com.hyrrapp.modules.automation.service.OutboxConsumerDeduplicationService`), recording `eventId` to prevent processing duplicate deliveries.
3. **Poison Pill Handling:** Events that fail processing 5 times are routed to an outbox dead-letter queue (DLQ) with alert notification to system operators.

