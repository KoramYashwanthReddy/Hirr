# HirrApp — Module 06 Deliverable 8: Distributed Workflow & Consistency Strategy

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 06 — Recruitment Microservices Architecture & Migration Strategy
- **Deliverable:** Deliverable 8 — Distributed Workflow & Consistency Strategy
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Role:** Principal Distributed Systems Architect, Senior Enterprise Integration Engineer
- **Status:** APPROVED / CANONICAL DISTRIBUTED CONSISTENCY SPECIFICATION

### Executive Overview
This document specifies the distributed workflow management, consistency guarantees, saga patterns, and failure recovery mechanisms for HirrApp's recruitment operations when crossing service boundaries.

**Core Principle:** 
Distributed Two-Phase Commit (2PC) is **STRICTLY AVOIDED** due to coordinator blocking hazards and latency overhead. Multi-service recruitment workflows rely on **Local ACID Transactions** within each service boundary combined with **Choreographed or Orchestrated Sagas** using compensating transactions and idempotent retries.

---

## 2. Distributed Workflow Inventory & Consistency Guarantees

| Business Workflow | Participating Services | Consistency Model | Failure Point | Compensation / Recovery Strategy |
| :--- | :--- | :--- | :--- | :--- |
| **1. Application Submission** | Core Monolith, Ledger | Local ACID | Duplicate submission | Idempotency ledger returns cached HTTP 201 response. |
| **2. Pipeline Progression** | Core Monolith, Outbox | Local ACID | Optimistic lock conflict | Return HTTP 409 Conflict; client re-fetches latest Kanban board. |
| **3. Interview Booking** | Core Monolith, Calendar | ACID + Eventual | External calendar outage | Local booking succeeds; outbox retries external sync with backoff. |
| **4. Scorecard Submission** | Core Monolith | Local ACID | Concurrent submission | Entity version locking; permanent lockdown on submit. |
| **5. Hiring Decision** | Core Monolith | Local ACID | Missing consensus | Rejects decision if passing scorecards are incomplete. |
| **6. Offer Delivery** | Offer Service, Core, Outbox| Orchestrated Saga | Email dispatch failure | Offer remains in `OFFERED`; outbox retries email delivery. |
| **7. Offer Expiration** | Offer Service, Core | Scheduled Saga | Scheduler crash | Idempotent cron queries past-due offers on restart. |
| **8. Pre-Hire to Final Hire** | Offer, PreHire, Core, Jobs | **Orchestrated Saga** | Requisition openings = 0 | **Compensating Action:** Roll back hire; alert recruiter to increase requisition headcount. |

---

## 3. Deep Dive: Pre-Hire to Final Hire Orchestrated Saga

The transition to `HIRED` is the most critical distributed workflow in the recruitment platform. It spans candidate offer acceptance, background check clearance, application state mutation, and requisition opening decrements:

```mermaid
sequenceDiagram
    autonumber
    actor Candidate as Candidate
    participant OfferSvc as Offer Service
    participant Outbox as Transactional Outbox
    participant PreHireSvc as Pre-Hire Service
    participant AppSvc as Application Lifecycle Service
    participant JobSvc as Jobs & Requisitions Service

    Candidate->>OfferSvc: POST /api/offers/{id}/accept
    OfferSvc->>OfferSvc: Mark status = ACCEPTED (Local ACID)
    OfferSvc->>Outbox: Publish OfferAcceptedEvent
    
    Outbox-->>PreHireSvc: Consume OfferAcceptedEvent
    PreHireSvc->>PreHireSvc: Initiate Background Checks (PENDING)
    
    Note over PreHireSvc: External Background Checks Pass
    PreHireSvc->>PreHireSvc: Mark status = CLEARED (Local ACID)
    PreHireSvc->>Outbox: Publish PreHireClearedEvent
    
    Outbox-->>AppSvc: Consume PreHireClearedEvent
    AppSvc->>JobSvc: RPC: TryDecrementOpenings(jobId)
    alt Headcount Available (openings > 0)
        JobSvc->>JobSvc: openings_count = openings_count - 1
        JobSvc-->>AppSvc: Headcount Decremented OK
        AppSvc->>AppSvc: Advance status = HIRED (REC-005)
        AppSvc->>Outbox: Publish CandidateHiredEvent
    else Headcount Exhausted (openings == 0)
        JobSvc-->>AppSvc: Error: ZERO_OPENINGS_REMAINING
        AppSvc->>AppSvc: Hold in OFFER_ACCEPTED (Do NOT mark HIRED)
        AppSvc->>Outbox: Publish RequisitionExhaustionAlert
        Note over AppSvc: SAGA COMPENSATION: Alert Hiring Manager & HR Lead
    end
```

---

## 4. Idempotency Guarantees & Duplicate Protection

Every distributed operation enforces strict idempotency rules:

1. **Submission Ledger:** All external write requests must submit a client-generated UUIDv4 `Idempotency-Key`. The ledger returns cached responses for duplicates within a 24-hour window.
2. **Consumer Message Deduplication:** Every domain event consumer records processed message IDs in a durable `consumer_dedup_ledger` table (`eventId VARCHAR(100) PRIMARY KEY`). If a redelivered message arrives, the consumer detects the existing ID and acknowledges the message without re-executing business logic.
3. **Natural Key Deduplication:** Business invariants act as secondary idempotency guards (e.g. `UNIQUE (user_id, job_id)` prevents creating duplicate active application rows even if an idempotency key is bypassed).

---

## 5. Candidate-Facing Failure Behavior & Graceful Degradation

- **Transient Email Outage:** Candidate sees successful on-screen confirmation with application reference number; notification email delivers asynchronously when the provider recovers.
- **Calendar API Outage:** Interview booking displays confirmed status on the web portal; calendar `.ics` download link is immediately available as a fallback while automated Google/Outlook sync retries in the background.
- **Concurrency Collision:** Candidate receiving an offer that was modified concurrently by HR receives HTTP 409 with an instruction to review the updated offer terms.

