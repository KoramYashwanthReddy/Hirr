# HirrApp — Module 03 Deliverable E: Reliability, Concurrency & Runtime Performance Audit

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 03 — Non-Destructive Repository, Database & Migration Audit
- **Deliverable:** Deliverable E — Reliability, Concurrency & Runtime Performance Audit
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Audit Date:** October 2026
- **Auditor Role:** Principal Software Architect, Senior Reliability Engineer, Database Performance Specialist
- **Status:** APPROVED / CANONICAL AUDIT EVIDENCE

### Executive Overview
This audit evaluates the reliability, concurrency control, caching mechanisms, transactional integrity, and external fault tolerance of HirrApp's recruitment subsystem under production load.

Key reliability findings:
1. **Optimistic Locking:** `JobApplication` incorporates an `@Version` column (`version` in PostgreSQL), protecting against lost updates during concurrent edits by multiple recruiters.
2. **Golden Idempotency Ledger:** The `job_application_submission_ledger` table (introduced in `V74_1`) effectively prevents double-submissions and network retry duplicates.
3. **Dual-Write Vulnerability in Recruitment Events:** While HirrApp contains an enterprise `TransactionalOutboxService` in `com.hyrrapp.modules.automation`, the recruitment modules (`application`, `recruitment`, `interview`, `hiringmanager`) currently bypass this outbox, relying on synchronous or in-process Spring events. This introduces dual-write risks (database commit succeeds, but notification dispatch fails).
4. **Redis Cache Failover Behavior:** Rate limiting and token caching use Redis 7. While rate limiting fails open gracefully during transient Redis outages, session validation must be hardened against connection timeouts.

---

## 2. Concurrency Control & Database Locking

### 2.1 Optimistic Locking on Applications
- **Mechanism:** `JobApplication.version` mapped to `BIGINT NOT NULL DEFAULT 1` in `V68_1__job_application_lifecycle_enhancements.sql`.
- **Behavior:** Hibernate automatically checks the row version during `UPDATE job_applications SET ..., version = version + 1 WHERE id = ? AND version = ?`. If two recruiters simultaneously reassign or advance a candidate, the second transaction encounters an `OptimisticLockingFailureException`.
- **Audit Finding:** COMPLIANT. However, REST controllers currently lack a customized exception handler mapping `OptimisticLockingFailureException` to `409 Conflict` with a user-friendly retry message, resulting in generic `500 Internal Server Error` responses in certain edge cases.
- **Remediation Target:** Add standard global exception handler for `OptimisticLockException` in Module 26.

### 2.2 Pipeline Drag-and-Drop Contention
- When recruiters reorganize candidate kanban boards, bulk stage updates or rapid card shifts can trigger row locks on `recruitment_stages`.
- **Audit Observation:** Stage display orders are updated without row-level locking, which can cause stage order collisions when two admins customize pipeline stages simultaneously.
- **Remediation Target:** Implement transactional sequence re-indexing in Module 24.

---

## 3. Idempotency & Duplicate Prevention

### 3.1 Submission Ledger Architecture
- **Table:** `job_application_submission_ledger` (`V74_1`)
- **Key Columns:** `idempotency_key` (VARCHAR(100) UNIQUE), `user_id`, `job_id`, `submission_hash`, `status`, `response_payload_json`.
- **Workflow:**
  1. Candidate client generates a unique UUIDv4 `Idempotency-Key` header.
  2. `JobApplicationSubmissionService` checks ledger before initiating processing.
  3. If key exists with `COMPLETED`, cached JSON response is returned immediately.
  4. If key exists with `IN_PROGRESS`, request yields `409 Conflict / Request in Progress`.
- **Audit Finding:** EXCELLENT. Meets Tier-1 financial and enterprise ATS idempotency standards.

---

## 4. Redis Caching, State & Rate Limiting

### 4.1 Rate Limiting Architecture
- **Implementation:** `RateLimitingFilter` (`com/hyrrapp/config/RateLimitingFilter.java`).
- **Algorithm:** Redis token bucket / sliding window counter.
- **Limits:** Scoped by IP and authenticated user email. Public submission endpoints are restricted to prevent automated spam applications.
- **Fail-Open Policy:** If the Redis cluster is unreachable, `RateLimitingFilter` logs a warning and permits requests to proceed rather than taking down the entire application.

### 4.2 Caching Strategy & Invalidation
- **Current Cache Usage:** Caches user permissions, reference data (stage names, company settings), and token revocation lists.
- **Gaps:** Recruitment analytics (`RecruitmentAnalyticsController`) execute expensive SQL aggregations on every request without caching metrics in Redis.
- **Remediation Target:** Introduce 5-minute sliding TTL cache for recruitment pipeline metrics in Module 45.

---

## 5. Transactional Integrity & The Outbox Pattern

### 5.1 Outbox Infrastructure Audit
- HirrApp contains a complete transactional outbox suite in `com.hyrrapp.modules.automation`:
  - `OutboxEvent` (Entity & DB Table `outbox_events`)
  - `TransactionalOutboxService`
  - `ReliableOutboxEventPublisher`
  - `OutboxConsumerDeduplicationService`
  - `OutboxObservabilityMetrics`

### 5.2 Recruitment Event Gap (Dual-Write Risk)
- **Current Finding:** Code search confirms `com.hyrrapp.modules.application` and `com.hyrrapp.modules.recruitment` do **NOT** currently call `TransactionalOutboxService`.
- **Failure Scenario:**
  1. Recruiter advances candidate to `OFFER` stage.
  2. Database transaction commits `job_applications.status = OFFER`.
  3. Spring's in-memory `ApplicationEventPublisher` attempts to send an outbound offer notification email via SMTP.
  4. SMTP server times out or network blips.
  5. The application status remains updated in PostgreSQL, but candidate never receives the offer email and no outbox retry record exists!
- **Remediation Target:** In Module 24 (Recruitment Workflow Engine & State Machine), integrate all state transitions with `TransactionalOutboxService` so event dispatching is guaranteed via transactional outbox.

---

## 6. External Integration Resilience & Fault Tolerance

### 6.1 Calendar Integration Resilience
- **Components:** `com.hyrrapp.modules.calendar` (Google Calendar, Outlook iCal).
- **Audit Finding:** External calendar API calls are made asynchronously via `@Async`, preventing thread pool starvation on HTTP request threads. However, external API backoff and exponential retry strategies are not uniformly configured.
- **Remediation Target:** Implement Resilience4j circuit breakers on external calendar integrations in Module 25.

### 6.2 Database Connection Pool Sizing
- **Config:** HikariCP configured with:
  - `maximum-pool-size: 20`
  - `minimum-idle: 5`
  - `connection-timeout: 30000ms`
  - `idle-timeout: 600000ms`
- **Assessment:** Well-tuned for monolith single-node execution. When scaling out to multiple container replicas, total connections against PostgreSQL 16 on port 5432 must be capped to prevent exceeding PostgreSQL `max_connections` (default 100).

---

## 7. Reliability Recommendations & Roadmap Targets

| ID | Reliability Item | Current Risk | Remediation Roadmap Target |
| :--- | :--- | :--- | :--- |
| **REL-01** | Connect recruitment transitions to `TransactionalOutboxService` | High (Dual-write lost events) | Module 24 |
| **REL-02** | Add `OptimisticLockingFailureException` handler (409 Conflict) | Low (Generic 500 on collision) | Module 26 |
| **REL-03** | Redis caching for recruitment analytics aggregates | Medium (DB slow query spikes) | Module 45 |
| **REL-04** | Circuit breaker on Google/Outlook Calendar synchronization | Medium (Thread exhaustion) | Module 25 |
| **REL-05** | Batch stage transition API with transactional atomicity | Low (Client-side loop failures) | Module 26 |
