# MODULE 01 — HIRRAPP RECOMMENDATION ENGINE IMPLEMENTATION DEPENDENCY MAP

**Platform:** HirrApp Enterprise Recruitment & Career Management Platform  
**Module:** 01 — Recommendation Engine Architecture & Existing Codebase Audit  
**Status:** COMPLETE (Audited & Verified)  
**Author:** Principal Software Architecture & Engineering Review  
**Date:** October 2026  

---

## 1. Roadmap Architecture: 40 Modules across 8 Phases

The complete HirrApp Recommendation Engine roadmap is structured into **8 sequential phases containing 40 focused engineering modules**. This staged progression guarantees continuous validation, zero architectural regressions, and incremental production readiness.

```mermaid
graph TD
    P1["Phase 1: Foundation & Contracts<br/>(Modules 01 - 05)"]
    P2["Phase 2: Job Matching & Discovery<br/>(Modules 06 - 10)"]
    P3["Phase 3: Social & Talent Discovery<br/>(Modules 11 - 15)"]
    P4["Phase 4: Recruiter & Requisition Engine<br/>(Modules 16 - 20)"]
    P5["Phase 5: Ranking, Scoring & Explanations<br/>(Modules 21 - 25)"]
    P6["Phase 6: Caching & Performance<br/>(Modules 26 - 30)"]
    P7["Phase 7: Real-Time & Event Triggers<br/>(Modules 31 - 35)"]
    P8["Phase 8: Analytics, Observability & Sign-Off<br/>(Modules 36 - 40)"]

    P1 --> P2
    P1 --> P3
    P2 --> P4
    P3 --> P4
    P4 --> P5
    P5 --> P6
    P6 --> P7
    P7 --> P8
```

---

## 2. Phase-by-Phase Module Breakdown & Dependencies

### Phase 1: Architecture, Contracts & Data Models (Modules 01 – 05)
* **Module 01: Recommendation Engine Architecture & Existing Codebase Audit** *(Current Module — Complete)*
  * Establishes verified baseline, security boundaries, audit deliverables, and reuse catalog.
* **Module 02: Recommendation Domain Models, DTOs & Shared Contracts**
  * *Prerequisites:* Module 01.
  * *Deliverables:* Java DTOs (`JobRecommendationDto`, `CandidateRecommendationDto`), Enums (`RecommendationCategory`, `FeedbackAction`), Request/Response records.
  * *Reusability:* Extends [ApiResponse.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/api/ApiResponse.java) and [PageResponse.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/api/PageResponse.java).
* **Module 03: Database Persistence, Schema Alignment & Baseline Migrations**
  * *Prerequisites:* Module 02.
  * *Deliverables:* Formalize `job_postings` in `schema.sql`, add missing columns to `user_job_preferences`, introduce `user_saved_jobs`.
* **Module 04: Recommendation Security, Role Filtering & Exclusion Enforcement**
  * *Prerequisites:* Module 02, 03.
  * *Deliverables:* Spring Security annotations, explicit `SUPER_ADMIN`/`ADMIN` rejection filters, tenant company validation helper.
* **Module 05: Core Orchestration Service & Strategy Framework**
  * *Prerequisites:* Module 02, 04.
  * *Deliverables:* `RecommendationOrchestratorService`, `RecommendationCategoryStrategy<T>` interface, Spring Strategy auto-wiring.

---

### Phase 2: Candidate Job Recommendations & Similar Jobs (Modules 06 – 10)
* **Module 06: User Preference Matching Strategy**
  * Evaluates `UserJobPreference` (desired job titles, work modes, preferred locations, salary bounds).
* **Module 07: User Skill Alignment & Profile Matching Strategy**
  * Compares `UserSkill` against `job_postings.skills`.
* **Module 08: Personalized Job Recommendation Feed API**
  * Exposes `GET /api/v1/recommendations/jobs`.
* **Module 09: Similar Job Recommendations Engine**
  * Content-based similarity between job postings (industry, title, department, skills). Exposes `GET /api/v1/recommendations/jobs/similar`.
* **Module 10: Job Seeker Recommendation UI Integration**
  * Connects `jobs.html` / `jobs.js` to live recommendation feeds; replaces generic search with personalized tabs.

---

### Phase 3: Professional Discovery & Network Recommendations (Modules 11 – 15)
* **Module 11: Company Discovery & Recommendation Strategy**
  * Upgrades `NetworkDiscoveryServiceImpl.recommendCompanies()` with user preference alignment and trending hiring velocity.
* **Module 12: People & Peer Recommendation Strategy**
  * Upgrades `NetworkDiscoveryServiceImpl.recommendPeople()` with shared skill intersections and alumni/industry connections.
* **Module 13: Recruiter Discovery for Job Seekers**
  * Suggests relevant recruiters hiring in the candidate's target track.
* **Module 14: Skill Gap & Learning Recommendations**
  * Analyzes jobs in target title and recommends high-frequency skills the user lacks.
* **Module 15: Network & Discovery UI Integration**
  * Updates `network/index.html` and `profile-card.js` with live multi-category recommendations.

---

### Phase 4: Recruiter Talent Discovery & Requisition Matching (Modules 16 – 20)
* **Module 16: Candidate-to-Job Matching Engine**
  * Core multi-tenant matching engine evaluating candidate pool against requisition requirements.
* **Module 17: Recruiter Candidate Discovery API**
  * Implements `GET /api/v1/recommendations/candidates` (resolving the frontend 404 gap in `candidates.api.js`).
* **Module 18: Similar Candidate & Talent Pool Recommendations**
  * Recommends past applicants who fit new requisitions.
* **Module 19: Hiring Manager Requisition Action Engine**
  * Recommends urgent pipeline actions (unreviewed candidates, pending interview decisions).
* **Module 20: Recruiter Workspace UI Integration**
  * Activates `app/recruiter/candidates/` and `app/hiring-manager/candidates/` with live candidate recommendation feeds.

---

### Phase 5: Advanced Ranking, Explanations & Feedback Loops (Modules 21 – 25)
* **Module 21: Multi-Factor Recommendation Scoring & Weighting Engine**
  * Configurable weight matrix (Skill Match: 40%, Location: 20%, Title: 20%, Experience: 10%, Recency: 10%).
* **Module 22: Natural Language Recommendation Explainer Engine**
  * Generates explainable reason tags ("Why am I seeing this?").
* **Module 23: Recommendation Feedback & Negative Signal Engine**
  * Persists dismissals, "not interested", and block actions to exclude targets from future feeds.
* **Module 24: Recommendation Controls & Personalization Settings**
  * User-facing sliders and toggles for recommendation strictness.
* **Module 25: Interviewer Preparation & Evaluation Guidance Engine**
  * Provides tailored question rubrics and skill verification guidance for interviewers.

---

### Phase 6: Redis Caching, Invalidation & Performance (Modules 26 – 30)
* **Module 26: Redis Recommendation Cache Layer**
  * Cache keys registered in `RedisKeyService` with optimized TTLs.
* **Module 27: Smart Cache Invalidation Triggers**
  * Extends `CacheInvalidationService` to clear user/company recommendation caches on profile or job updates.
* **Module 28: Cold-Start Mitigation & Fallback Algorithms**
  * Heuristic fallback for zero-profile users and sparse requisitions.
* **Module 29: Database Index Optimization & Query Tuning**
  * PostgreSQL composite indexes for sub-50ms candidate matching queries.
* **Module 30: High-Concurrency Load & Stress Testing**
  * Stress testing under 500 concurrent recommendation requests.

---

### Phase 7: Real-Time Updates & Event-Driven Triggers (Modules 31 – 35)
* **Module 31: Outbox Event Integration for Recommendations**
  * Publishes recommendation lifecycle events through existing `OutboxEvent` infrastructure.
* **Module 32: Asynchronous Recommendation Precomputation Workers**
  * Background worker to warm top recommendation caches off-peak.
* **Module 33: WebSocket Push for Instant High-Confidence Matches**
  * Instant browser notifications via STOMP WebSocket when match score > 90%.
* **Module 34: Email Digest & Recommendation Notification Delivery**
  * Weekly curated match digests via existing `MailService`.
* **Module 35: Data Retention, GDPR Compliance & Privacy Pruning**
  * Automated pruning of stale recommendation logs and feedback dismissals.

---

### Phase 8: Analytics, Observability & Final Acceptance (Modules 36 – 40)
* **Module 36: Recommendation Telemetry & Click-Through Rate (CTR) Metrics**
  * Micrometer counters and timers for feed impressions, clicks, applications, and dismissals.
* **Module 37: Admin Operational Health Dashboard**
  * Exposes system-level recommendation throughput and latency to `SUPER_ADMIN` in `/app/admin/system-health`.
* **Module 38: End-to-End Security & Penetration Audit**
  * Verifies administrative exclusion, tenant boundaries, and candidate privacy protection.
* **Module 39: Cross-Browser & Mobile Acceptance Testing**
  * Full responsive verification across desktop, tablet, and mobile views.
* **Module 40: Production Release Candidate & Final Engineering Sign-Off**
  * Final production checklist, rollback procedures, and runbook sign-off.

---

## 3. High-Risk Integration Points & Mitigation Strategies

| High-Risk Integration Point | Risk Description | Architectural Mitigation Strategy |
| :--- | :--- | :--- |
| **Recruiter Cross-Tenant Data Leakage** | Recruiter discovering candidates from confidential requisitions of competing companies. | Enforce company ID extraction solely from verified `CompanyMember` records; validate at service boundary. |
| **In-Memory Query Bottlenecks** | Existing `recommendPeople()` executes `findAll()` in memory, causing OOM under large user tables. | Migrate to database-level SQL pagination (`Pageable`) and indexed criteria queries in Module 03/06. |
| **Admin Privilege Confusion** | Administrators accidentally accessing user recommendation feeds or corrupting analytics. | Explicit security filter check rejecting `ADMIN` and `SUPER_ADMIN` with `403 Forbidden` across all recommendation routes. |
| **Cache Stampede on New Postings** | Multiple concurrent users hitting un-cached recommendation queries when a top company posts a job. | Use Redis distributed locks ([RedisLockService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/redis/RedisLockService.java)) to serialize cache warming. |

---

## 4. Parallelization Opportunities

Once Phase 1 (Modules 01–05) completes the shared contracts, data models, and core orchestration framework:
* **Track A (Candidate Track):** Modules 06, 07, 08, 09, 10 can proceed in parallel with Track B.
* **Track B (Recruiter Track):** Modules 16, 17, 18, 19, 20 can proceed simultaneously using the shared contracts.
* **Track C (Social & Network Track):** Modules 11, 12, 13 can run concurrently as an extension of the existing `follow` module.
