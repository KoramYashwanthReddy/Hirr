# HirrApp — Module 05 Deliverable C: Service Boundary Assessment & Modularity Analysis

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 05 — Recruitment Domain Model, Service Boundaries & Data Ownership Architecture
- **Deliverable:** Deliverable C — Service Boundary Assessment & Modularity Analysis
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Roles:** Principal Software Architect, Microservices Specialist, Spring Boot Enterprise Engineer
- **Status:** APPROVED / CANONICAL SERVICE BOUNDARY BASELINE

### Executive Overview
This document evaluates the architectural boundaries of 13 candidate services within the HirrApp recruitment ecosystem. Every candidate service is assessed against 12 architectural dimensions (business cohesion, transactional boundaries, scaling requirements, data ownership, security, operational cost, and failure isolation).

**Core Architectural Verdict:** 
Logical domain boundaries are strictly distinguished from physical microservices. HirrApp is to be hardened as a **Modular Monolith** throughout Phases 1–4. Premature physical decomposition into 13 distributed services is **ARCHITECTURALLY UNJUSTIFIED** and would introduce massive operational overhead, distributed transaction failures, and latency spikes. Only edge services with distinct scaling profiles (Notifications and Analytics) qualify as legitimate future extraction candidates.

---

## 2. Service Boundary Evaluation Taxonomy

Each service boundary is categorized using the approved taxonomy:
- `MODULAR_MONOLITH_BOUNDARY`: High cohesion; maintained as an isolated Java package with explicit public interfaces and internal repositories inside the monolith.
- `KEEP_WITHIN_EXISTING_MODULE`: Tightly coupled with current core tables; premature separation would break ACID transactions.
- `FUTURE_INDEPENDENT_SERVICE`: Asynchronous edge service that can be safely extracted post-outbox implementation.
- `SEPARATION_CANDIDATE`: Candidate for eventual extraction once cross-domain JPA references are converted to scalar IDs.
- `NOT_JUSTIFIED`: Low traffic, shared transactional boundaries, or high coupling makes microservice extraction detrimental.

---

## 3. Systematic Assessment of the 13 Candidate Services

### 3.1 Candidate Profile Service
- **Domain Scope:** Candidate profile, resumes, education, work experience, portfolio assets.
- **Evaluation:** High transactional cohesion with user authentication; moderate scale.
- **Transactional Boundary:** Local ACID for profile updates; reads across search.
- **Classification:** **`KEEP_WITHIN_EXISTING_MODULE`** (`com.hyrrapp.modules.candidate`)
- **Justification:** Candidate profile data is closely linked to `User` and authentication sessions. Retaining it within the modular monolith avoids distributed authentication tokens and network hops during login.

---

### 3.2 Application Management Service
- **Domain Scope:** Application submission, validation, status lifecycle, idempotency ledger, reapplication rules.
- **Evaluation:** Core transactional engine of the platform. Requires immediate ACID consistency on submissions and state transitions.
- **Transactional Boundary:** Strict ACID transaction spanning `job_applications`, `job_application_submission_ledger`, and `job_application_status_history`.
- **Classification:** **`MODULAR_MONOLITH_BOUNDARY`** (`com.hyrrapp.modules.application`)
- **Justification:** Decomposing this into an independent microservice today would require 2-Phase Commit (2PC) or complex Saga compensations for everyday candidate submissions. It must remain the core anchor of the modular monolith.

---

### 3.3 Recruitment Pipeline Service
- **Domain Scope:** Customizable stages, Kanban board projections, stage order sequencing.
- **Evaluation:** Primarily query-heavy with low write volume (stage movements and configuration updates).
- **Transactional Boundary:** Local update of `current_stage_id`.
- **Classification:** **`KEEP_WITHIN_EXISTING_MODULE`** (Consolidate into `application` module)
- **Justification:** Pipeline stages are an intrinsic structural property of job applications. Separating stages into a distinct service creates unnecessary remote queries for every Kanban board load.

---

### 3.4 Candidate Screening & Qualification Service
- **Domain Scope:** Pre-screening rubrics, automated qualification scoring, screening overrides.
- **Evaluation:** Self-contained rule evaluation. Writes to `candidate_evaluations` and `job_screening_criteria`.
- **Transactional Boundary:** Local ACID when recording reviewer scores.
- **Classification:** **`MODULAR_MONOLITH_BOUNDARY`** (`com.hyrrapp.modules.recruitment.screening`)
- **Justification:** Clean bounded context with versioned rubrics (`V88_1`). Well-suited for package-level modularity with explicit `ScreeningService` interface.

---

### 3.5 Interview Management Service
- **Domain Scope:** Interview rounds, interviewer assignments, scheduling slots, double-booking prevention.
- **Evaluation:** High coordination between recruiter requests, interviewer calendars, and candidate confirmations.
- **Transactional Boundary:** Local transaction with row-level locks on interviewer time slots to prevent double-booking.
- **Classification:** **`MODULAR_MONOLITH_BOUNDARY`** (`com.hyrrapp.modules.interview`)
- **Justification:** Requires atomic mutual exclusion locks during booking. External calendar sync is already isolated via `@Async` and should be wired to outbox rather than extracted physically.

---

### 3.6 Evaluation & Scorecard Service
- **Domain Scope:** Structured competency scorecards, rating rubrics, immutable feedback locking, blind review redaction.
- **Evaluation:** Self-contained write-once evaluation entries.
- **Transactional Boundary:** Atomic insertion and locking of `interview_evaluations`.
- **Classification:** **`MODULAR_MONOLITH_BOUNDARY`** (`com.hyrrapp.modules.interview.evaluation`)
- **Justification:** Deeply coupled to interview rounds. Unifying the dual models within the monolith provides high cohesion without network overhead.

---

### 3.7 Hiring Decision Service
- **Domain Scope:** Committee consensus synthesis, formal decision records, approval signature workflows.
- **Evaluation:** Low-frequency, high-governance decision recording.
- **Transactional Boundary:** Local transaction updating `hiring_decisions` and triggering state change.
- **Classification:** **`MODULAR_MONOLITH_BOUNDARY`** (`com.hyrrapp.modules.recruitment.decision`)
- **Justification:** Resolves critical defect AUD-RISK-002 by centralizing decisions within the monolith's workflow engine.

---

### 3.8 Offer Management Service
- **Domain Scope:** Formal offer generation, salary band validation, counter-offers, versioning, candidate digital signatures.
- **Evaluation:** High compliance and audit sensitivity; self-contained state machine.
- **Transactional Boundary:** Local ACID on `job_offers` and `job_offer_version_history`.
- **Classification:** **`SEPARATION_CANDIDATE`** (Implement as `com.hyrrapp.modules.offer` in Monolith first)
- **Justification:** While highly cohesive and an ideal future microservice candidate, it must first be established as a stable domain within the monolith (Module 25 & 26) before physical network extraction.

---

### 3.9 Recruitment Communication Service
- **Domain Scope:** Contextual in-app messaging between hiring teams and candidates anchored to applications.
- **Evaluation:** Real-time chat messages and email delivery threads.
- **Transactional Boundary:** Local message persistence + asynchronous dispatch.
- **Classification:** **`MODULAR_MONOLITH_BOUNDARY`** (`com.hyrrapp.modules.communications`)
- **Justification:** Keeps candidate chat messages colocated with recruitment applications, preventing distributed joins when opening a candidate modal.

---

### 3.10 Notification Delivery Service
- **Domain Scope:** Multi-channel outbound alerts (SMTP email, WebSocket push, SMS).
- **Evaluation:** Asynchronous, fire-and-forget, highly I/O bound.
- **Transactional Boundary:** Decoupled via `outbox_events` table.
- **Classification:** **`FUTURE_INDEPENDENT_SERVICE`**
- **Justification:** The notification pipeline handles heavy I/O spikes and third-party SMTP/Twilio latencies. Consuming from Kafka or Outbox poller as an independent worker container prevents email bottlenecks from affecting core ATS API performance.

---

### 3.11 Recruitment Analytics Service
- **Domain Scope:** Conversion funnels, time-to-fill, recruiter velocity, sourcing channel ROI.
- **Evaluation:** Read-only analytical aggregations and background rollup projections.
- **Transactional Boundary:** Reads committed data; no transactional write contention.
- **Classification:** **`FUTURE_INDEPENDENT_SERVICE`**
- **Justification:** Analytical queries can degrade operational database performance. Extracting analytics to an independent service backed by a read replica or Elasticsearch/ClickHouse warehouse protects operational transaction throughput.

---

### 3.12 Subscription & Entitlement Service
- **Domain Scope:** Recruitment capability gating (custom stages, blind screening, SLA tracking).
- **Evaluation:** Read-intensive authorization evaluation; low write volume (Stripe webhook updates).
- **Transactional Boundary:** Cached in Redis with sliding TTL.
- **Classification:** **`KEEP_WITHIN_EXISTING_MODULE`** (`com.hyrrapp.modules.company` / `billing`)
- **Justification:** Entitlement checks occur on every incoming API request. Keeping policy evaluation in-process via `CompanyAccessPolicyService` backed by Redis ensures sub-millisecond gateway latency.

---

### 3.13 Audit & Compliance Service
- **Domain Scope:** Immutable append-only audit trail, tamper-proof logs, GDPR candidate data erasure.
- **Evaluation:** Append-only ledger; high compliance requirements.
- **Transactional Boundary:** Asynchronously populated from outbox events.
- **Classification:** **`MODULAR_MONOLITH_BOUNDARY`** (`com.hyrrapp.modules.persistence.audit`)
- **Justification:** Monolith event listeners or outbox pollers can write audit logs cleanly without requiring distributed network overhead.

---

## 4. Master Service Boundary Classification Summary

| Candidate Service | Target Package | Architecture Classification | Operational Justification | Recommended Migration Phase |
| :--- | :--- | :--- | :--- | :--- |
| **Candidate Profile Service** | `com.hyrrapp.modules.candidate` | `KEEP_WITHIN_EXISTING_MODULE` | Tightly coupled with user session | Phase 2 |
| **Application Management Service**| `com.hyrrapp.modules.application` | `MODULAR_MONOLITH_BOUNDARY` | Core ACID state machine anchor | Phase 2 |
| **Recruitment Pipeline Service** | `com.hyrrapp.modules.application` | `KEEP_WITHIN_EXISTING_MODULE` | Natural child of application context | Phase 2 |
| **Screening & Assessment Service**| `com.hyrrapp.modules.recruitment` | `MODULAR_MONOLITH_BOUNDARY` | Clear rubric aggregate boundaries | Phase 2 |
| **Interview Management Service** | `com.hyrrapp.modules.interview` | `MODULAR_MONOLITH_BOUNDARY` | Double-booking lock coordination | Phase 3 |
| **Evaluation & Scorecard Service** | `com.hyrrapp.modules.interview` | `MODULAR_MONOLITH_BOUNDARY` | High cohesion with interview rounds | Phase 3 |
| **Hiring Decision Service** | `com.hyrrapp.modules.recruitment` | `MODULAR_MONOLITH_BOUNDARY` | Governance consensus engine | Phase 3 |
| **Offer Management Service** | `com.hyrrapp.modules.offer` | `SEPARATION_CANDIDATE` | Self-contained lifecycle; future microservice | Phase 3 (Monolith), Phase 6 (Extract) |
| **Communication Service** | `com.hyrrapp.modules.communications`| `MODULAR_MONOLITH_BOUNDARY` | Low latency application context chat | Phase 3 |
| **Notification Delivery Service** | `com.hyrrapp.modules.notification` | **`FUTURE_INDEPENDENT_SERVICE`** | High I/O spike isolation | Phase 4 (Async Worker) |
| **Recruitment Analytics Service** | `com.hyrrapp.modules.analytics` | **`FUTURE_INDEPENDENT_SERVICE`** | Heavy analytical read replica queries | Phase 4 (Read Replica) |
| **Subscription Entitlement Service**| `com.hyrrapp.modules.company` | `KEEP_WITHIN_EXISTING_MODULE` | Sub-millisecond gateway gate | Phase 2 |
| **Audit & Compliance Service** | `com.hyrrapp.modules.persistence` | `MODULAR_MONOLITH_BOUNDARY` | Centralized append-only audit log | Phase 4 |

