# Module 31: Distributed Consistency & Recovery Audit

## Executive Summary
Module 31 implements the distributed consistency, reconciliation, and failure recovery architecture for the HirrApp enterprise recruitment platform. As recruitment workflows progress across boundaries—from candidate application submission, screening, interview scheduling with third-party calendars, multi-stage scorecard evaluations, formal hiring approvals, offer generation, offer delivery/negotiation, acceptance, pre-hire background checks, to final hiring confirmation—partial failures and network partitions can introduce state divergence between authoritative domain entities, projection tables, and external platforms.

This audit establishes the baseline architectural landscape, existing recovery mechanisms from Modules 29 & 30, and the concrete distributed consistency invariants enforced by Module 31.

---

## 1. Architectural Landscape Audit
HirrApp operates as a modular monolith deployed against a centralized PostgreSQL database (port 5432). While transactional consistency is maintained within individual database transactions, distributed consistency challenges emerge at four critical boundaries:

1. **Transactional Outbox & Reliable Messaging Boundary (Modules 29 & 30):**
   - Outbox events (`outbox_events`) are captured atomically with domain state changes.
   - Consumers asynchronously process events via consumer inboxes (`outbox_consumer_inbox`).
   - If downstream consumers fail or delay processing, asynchronous projections (such as reporting tables, audit logs, and notification dispatchers) lag behind authoritative domain aggregates.

2. **External Integration Boundary (Modules 21 & 22 - Calendar Integration):**
   - External calendar providers (Google Calendar, Microsoft Graph) do not participate in HirrApp's ACID transactions.
   - Network timeouts, expired OAuth tokens, or remote 5xx errors can leave an internal `Interview` in `SCHEDULED` status while the external calendar event failed or remains unsynchronized.

3. **Multi-Step Asynchronous Business Workflows (Modules 26 & 27 - Offer to Onboarding):**
   - Candidate offer acceptance in Module 26 must trigger pre-hire verification and onboarding prerequisite workflow staging in Module 27.
   - If the pre-hire initiation transaction or event dispatch fails after offer acceptance commits, the candidate remains accepted but untracked in pre-hire verification.

4. **Terminal Pipeline Finalization (Modules 27 & 14 - Hiring Confirmation to Application Pipeline):**
   - Final hiring confirmation in Module 27 legally completes the hiring process.
   - The corresponding `JobApplication` status must be synchronized to `HIRED`. A failure in propagation leaves the application in an obsolete active pipeline stage.

---

## 2. Invariant Analysis: Forward Recovery vs. Backward Compensation

A central audit finding across the recruitment domain is the **asymmetry of compensation safety**:
- **Legally Authoritative States (Offers & Hires):**
  - Once a candidate accepts an offer (`JobOffer.status = ACCEPTED`), this constitutes a binding agreement. An automated system must **never** roll back, un-accept, or cancel an offer due to downstream staging errors.
  - Once a final hiring confirmation is completed (`FinalHiringConfirmation`), it cannot be automatically compensated. Any change requires executive HR intervention.
  - **Resolution Policy:** Mandatory **forward-recovery** via automated reconciliation sweeps.
- **Reversible Auxiliary States (Interviews & Drafts):**
  - Interview schedules and external calendar reservations are operational and reversible.
  - If an interview is cancelled or rescheduled, external calendar sync events can be safely compensated (cancelled/deleted) without compromising domain integrity.

---

## 3. Existing Capabilities Audit (Modules 29, 30 & Common Saga)
| Capability | Existing Location | Module 31 Integration |
| :--- | :--- | :--- |
| **Outbox Event Capture** | `outbox_events`, `TransactionalOutboxService` | Used to capture saga progression and reconciliation trigger events. |
| **Consumer Inbox & Idempotency** | `outbox_consumer_inbox`, `OutboxConsumerService` | Ensures idempotency of asynchronous reconciliation notifications. |
| **Generic Saga Framework** | `com.hyrrapp.common.saga.*` (`saga_instances`, `saga_steps`) | Reused to orchestrate multi-step recruitment workflows (`RecruitmentOnboardingSagaDefinition`). |
| **Calendar Sync Tracking** | `external_calendar_events` (`sync_status`) | Reconciled by `RecruitmentDistributedConsistencyService` to detect orphaned sync attempts. |
| **Audit Logs** | `recruitment_reconciliation_logs` (New) | Dedicated audit trail capturing every discrepancy detected, action taken, and error encountered. |

---

## 4. Key Audit Recommendations Implemented
1. **Dedicated Reconciliation Engine:** Implement scheduled and on-demand sweep mechanisms detecting orphaned states across Modules 26, 27, 21, 22, and 14.
2. **Explicit Compensation Guard:** Enforce hard policy barriers preventing automated reversal of legally binding recruitment actions.
3. **Idempotent Forward Recovery:** Ensure all reconciliation actions are idempotent and safe against repeated execution.
4. **Comprehensive Observability:** Expose operational REST endpoints for health checks, discrepancy inspections, and manual remediation triggers.

