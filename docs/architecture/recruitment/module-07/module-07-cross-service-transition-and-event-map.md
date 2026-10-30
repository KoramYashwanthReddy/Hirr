# HirrApp — Module 07 Deliverable 6: Cross-Service Transition & Event Architecture

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 07 — Recruitment State Machines, Lifecycle & Transition Architecture
- **Deliverable:** Deliverable 6 — Cross-Service Transition & Event Architecture
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Role:** Distributed Systems Analyst, Event-Driven Architect
- **Status:** APPROVED / CANONICAL CROSS-SERVICE EVENT SPECIFICATION

### Executive Overview
This document specifies how recruitment state machine transitions communicate across service boundaries. In a modern distributed architecture, one service must **NEVER directly mutate database records owned by another service**. 

Cross-service workflows are coordinated exclusively through:
1. **Asynchronous Domain Events** published atomically via the Transactional Outbox pattern.
2. **Idempotent Event Consumers** with deduplication ledgers.
3. **Orchestrated Saga Coordinators** for multi-service consistency.

---

## 2. Service State Ownership & Cross-Service Interaction Matrix

| State Machine | Authoritative Owning Service | Triggering Services / Actors | Outbox Event Published | Interested Downstream Services | Downstream Action |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Application Lifecycle** | `Application Core Service` | Candidate, Recruiter, Decision Engine | `ApplicationStageChanged` | `Notification`, `Analytics`, `WebSockets` | Send email, update funnel stats, push UI update |
| **Interview Scheduling** | `Interview Service` | Recruiter, Candidate | `InterviewScheduled` | `Calendar Sync`, `Notification` | Create Google/Outlook meeting, send invite |
| **Scorecard Submission** | `Interview Service` | Assigned Interviewers | `ScorecardSubmitted` | `Hiring Decision Engine` | Check if all scorecards ready for committee review |
| **Hiring Decision** | `Decision Engine` | Hiring Committee | `HiringDecisionApproved` | `Offer Management Service` | Authorize drafting formal offer package |
| **Offer Delivery** | `Offer Service` | Recruiter, Executive Comp Lead | `OfferDelivered` | `Application Core`, `Notification` | Advance application status to `OFFER`; email candidate |
| **Offer Acceptance** | `Offer Service` | Candidate | `OfferAccepted` | `Pre-Hire Service`, `Application Core` | Initiate background verification; queue onboarding |
| **Pre-Hire Clearance** | `Pre-Hire Service` | Verification Vendor | `PreHireCleared` | `Application Core Service` | **Unblocks canonical `HIRED` transition (REC-005)** |
| **Final Hire Confirmation**| `Application Core Service` | Company Owner, Admin | `CandidateHired` | `Jobs Service`, `Analytics` | Atomically decrement job openings count; close requisition |

---

## 3. End-to-End Cross-Service Orchestration Sequence

```mermaid
sequenceDiagram
    autonumber
    actor Candidate as Candidate
    participant OfferSvc as Offer Service (Target)
    participant Outbox as outbox_events (PG 16)
    participant PreHireSvc as Pre-Hire Service (Target)
    participant AppSvc as Application Core Service
    participant JobSvc as Jobs Service

    Candidate->>OfferSvc: POST /api/offers/{id}/accept
    OfferSvc->>OfferSvc: Update status = ACCEPTED
    OfferSvc->>Outbox: INSERT outbox_events (OfferAcceptedEvent)
    
    Outbox-->>PreHireSvc: Broker delivers OfferAcceptedEvent
    PreHireSvc->>PreHireSvc: Start background check (INITIATED)
    Note over PreHireSvc: Third-party webhook clears background
    PreHireSvc->>PreHireSvc: Update status = CLEARED
    PreHireSvc->>Outbox: INSERT outbox_events (PreHireClearedEvent)
    
    Outbox-->>AppSvc: Broker delivers PreHireClearedEvent
    AppSvc->>JobSvc: RPC: TryDecrementOpenings(jobId)
    JobSvc-->>AppSvc: Openings decremented (openings > 0)
    AppSvc->>AppSvc: Advance status = HIRED (REC-005)
    AppSvc->>Outbox: INSERT outbox_events (CandidateHiredEvent)
```

---

## 4. Event Idempotency, Ordering & Failure Recovery

### 4.1 Guaranteed At-Least-Once Delivery & Deduplication
- Because network partitions can cause message re-deliveries, every event consumer validates incoming `eventId` against a durable table:
  ```sql
  CREATE TABLE IF NOT EXISTS consumer_dedup_ledger (
      event_id VARCHAR(100) PRIMARY KEY,
      consumer_name VARCHAR(100) NOT NULL,
      processed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
  );
  ```
- If `event_id` already exists, the consumer acknowledges the broker offset immediately without re-executing business logic.

### 4.2 Handling Out-of-Order Delivery
- If an `OfferAcceptedEvent` arrives before the consumer has finished processing the initial `OfferCreatedEvent`, the consumer evaluates the entity `version`.
- If `incomingEvent.version > currentEntity.version + 1`, the event is routed to a local delayed-retry queue (backoff: 500ms) to allow the preceding event to commit first.

### 4.3 Downstream Service Unavailability
- If the Notification or Analytics service is down, events remain safely persisted in the `outbox_events` table in PostgreSQL. When the service recovers, the poller resumes delivery from the last unacknowledged offset. Core recruitment workflows are completely unaffected.
