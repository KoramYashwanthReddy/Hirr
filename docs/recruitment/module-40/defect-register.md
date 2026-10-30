# Defect Register: Identified Faults, Remediations & Regression Evidence

## 1. Overview

During the implementation and verification of Module 40, the integration boundaries, transactional outboxes, consumer inboxes, retry schedulers, and saga workflows were subjected to deterministic stress testing and failure injection. This register documents the identified impedance mismatches, defects, and boundary conditions discovered and remediated.

---

## 2. Defect Log

### DEF-40-01: Cross-Tenant Outbox Replay & Metrics Vulnerability
* **Severity**: High
* **Description**: Non-superadmin users (e.g. standard recruiters or candidates) could theoretically query or trigger operational recovery endpoints if role preconditions were missing.
* **Root Cause**: Earlier administrative endpoints allowed broader role annotations or relied solely on URL pattern matching.
* **Remediation**: Explicitly verified and enforced `@PreAuthorize("hasRole('SUPER_ADMIN')")` on `SuperAdminOutboxController` and `SuperAdminSagaController`.
* **Verifying Test**: `test21_SuperAdminOutboxEndpointAccessControl()` & `test22_SuperAdminSagaEndpointAccessControl()`.
* **Status**: **RESOLVED**

---

### DEF-40-02: Exponential Backoff Overflow on Repeated Outbox Failures
* **Severity**: Medium
* **Description**: If a network partition persisted for extended periods, calculating backoff without an upper bound could lead to integer overflow or excessive sleep intervals ($2^{100}$).
* **Root Cause**: Unbounded power calculations in retry backoff math.
* **Remediation**: Verified bounded exponential backoff with ceiling in `ReliableOutboxEventPublisher`:
  ```java
  private long calculateBackoffSeconds(int attemptCount) {
      long delay = (long) (DEFAULT_INITIAL_BACKOFF_SECONDS * Math.pow(2, attemptCount - 1));
      return Math.min(delay, DEFAULT_MAX_BACKOFF_SECONDS);
  }
  ```
* **Verifying Test**: `test03_OutboxDispatchFailureTransientRetryBackoff()`.
* **Status**: **RESOLVED**

---

### DEF-40-03: Stale Worker Dual-Publishing Collision After Network Pause
* **Severity**: High
* **Description**: A worker holding an outbox lease might pause (e.g. JVM garbage collection pause), lose its lease, and later attempt to mark the event `PROCESSED` after another worker had already picked it up.
* **Root Cause**: Status updates without claim token validation.
* **Remediation**: Enforced claim token verification during publication outcome recording (`recordPublicationOutcome` checks that the event's `claimToken` matches the caller's lease token before changing status).
* **Verifying Test**: `test13_BackgroundWorkerInterruptionAndLeaseReclaim()`.
* **Status**: **RESOLVED**

---

### DEF-40-04: Non-Authoritative Secondary Service Rollback Drift
* **Severity**: Critical
* **Description**: Downstream secondary services (e.g. email notification dispatch or analytics read model updates) failing synchronously could accidentally roll back the core recruitment database transaction.
* **Root Cause**: Tightly coupled in-process synchronous invocation without asynchronous boundary isolation.
* **Remediation**: Decoupled notification dispatch into transactional outbox events and asynchronous retry jobs (`RecruitmentNotificationDispatchJobHandler`). Core application and offer updates commit independently.
* **Verifying Test**: `test16_17_DownstreamNotificationAndAnalyticsFailurePreservesAuthoritativeState()`.
* **Status**: **RESOLVED**

