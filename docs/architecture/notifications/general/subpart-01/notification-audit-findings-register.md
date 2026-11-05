# Module 01: Notification Audit Findings Register & Remediation Traceability

**Document Reference:** `HIRR-NOTIF-MOD-01-FINDINGS`  
**Module Identifier:** `Module 01` (Fixed 50-Module Roadmap)  
**Total Reconciled Findings:** 22 (`FIND-NOTIF-001` through `FIND-NOTIF-022`)  
**Audit Baseline Commit:** `5bcd6c9537afb2a2c45b11b0eee4bdf725adf33c`  
**Audit Date:** October 31, 2026 — 20:55 IST  

---

## 1. Findings Reconciliation Summary

Every finding identified in the October 31, 2026 audit has been forensically verified against the actual working tree.

| Status Category | Count | Finding Identifiers |
| :--- | :---: | :--- |
| **Confirmed** | 20 | `FIND-NOTIF-001`, `FIND-NOTIF-002`, `FIND-NOTIF-003`, `FIND-NOTIF-004`, `FIND-NOTIF-005`, `FIND-NOTIF-006`, `FIND-NOTIF-007`, `FIND-NOTIF-008`, `FIND-NOTIF-009`, `FIND-NOTIF-010`, `FIND-NOTIF-011`, `FIND-NOTIF-012`, `FIND-NOTIF-013`, `FIND-NOTIF-014`, `FIND-NOTIF-015`, `FIND-NOTIF-016`, `FIND-NOTIF-017`, `FIND-NOTIF-018`, `FIND-NOTIF-019`, `FIND-NOTIF-020` |
| **Partially Confirmed** | 2 | `FIND-NOTIF-021`, `FIND-NOTIF-022` |
| **Not Reproduced** | 0 | None |
| **Already Resolved** | 0 | None |
| **Unverified** | 0 | None |
| **TOTAL** | **22** | |

---

## 2. Granular Register of All 22 Findings

### FIND-NOTIF-001 — Git Working Tree Preservation & Untracked Files
- **Original Audit Claim:** 100 new files in `services/hyrrapp-notification-service` reside in untracked Git status (`??`).
- **Affected Component:** `services/hyrrapp-notification-service/`
- **Verified Status:** **CONFIRMED**
- **Evidence:** `git status --porcelain` reveals exactly 100 untracked files (`??`) across `src/main/java` and `src/test/java`, plus 113 untracked docs in `docs/architecture/`.
- **Current Impact & Severity:** **CRITICAL (P0)** — Extreme vulnerability to accidental data destruction via `git clean -fd` or branch reset.
- **Original Responsible Module:** Module 01 / Phase 2 (Modules 11–25)
- **Remaining Remediation Action:** Stage and commit all 100 files under an explicit milestone commit once authorized by the user.
- **Acceptance Criteria:** `git status services/hyrrapp-notification-service` reports a clean working directory with zero untracked files.
- **Verification Method:** `git status --porcelain services/hyrrapp-notification-service`.
- **Dependencies:** User authorization.

### FIND-NOTIF-002 — Monolith Notification Test Isolation & FK Teardown Defect
- **Original Audit Claim:** Monolith notification test execution fails due to foreign key constraints on `CALENDAR_REMINDERS(USER_ID)`.
- **Affected Component:** `src/test/java/.../NotificationDeliveryWorkflowIntegrationTest.java`
- **Verified Status:** **CONFIRMED**
- **Evidence:** `mvnw.cmd test -Dtest=*Notification*Test` fails 21 tests. 6 tests in `NotificationDeliveryWorkflowIntegrationTest` fail with:
  `Referential integrity constraint violation: "FKKGNX00MGF9LPNDPYM53FB7L7J: PUBLIC.CALENDAR_REMINDERS FOREIGN KEY(USER_ID) REFERENCES PUBLIC.USERS(ID)"`.
- **Current Impact & Severity:** **CRITICAL (P0)** — Blocks automated CI/CD pipeline gating and prevents clean monolithic test execution.
- **Original Responsible Module:** Module 02 (Data Ownership) & Module 12 (Data Integrity)
- **Remaining Remediation Action:** In `NotificationDeliveryWorkflowIntegrationTest.java`, update `@BeforeEach setUp()` to delete `calendarReminderRepository.deleteAll()` before `userRepository.deleteAll()`.
- **Acceptance Criteria:** `mvn test -Dtest=NotificationDeliveryWorkflowIntegrationTest` executes with 0 failures and 0 errors.
- **Verification Method:** Surefire report XML inspection.
- **Dependencies:** None.

### FIND-NOTIF-003 — API Gateway Route Cutover Default Setting
- **Original Audit Claim:** Gateway routing for `/api/notifications/**` defaults to false, keeping traffic on the monolith.
- **Affected Component:** `services/hyrrapp-gateway/src/main/java/.../GatewayProperties.java`
- **Verified Status:** **CONFIRMED**
- **Evidence:** `GatewayProperties.java` declares `private boolean cutoverNotification = false;`.
- **Current Impact & Severity:** **HIGH (P1)** — Deployed edge traffic does not reach the notification microservice on port 8082 without explicit override.
- **Original Responsible Module:** Module 05 (API Gateway) & Module 36 (Migration)
- **Remaining Remediation Action:** Add `HIRR_GATEWAY_CUTOVER_NOTIFICATION=true` to deployment environment configurations.
- **Acceptance Criteria:** Gateway forwarding routes incoming `/api/notifications/unread-count` to `http://localhost:8082`.
- **Verification Method:** `GatewayServiceIntegrationTest` with cutover flag enabled.
- **Dependencies:** Microservice service health verification.

### FIND-NOTIF-004 — Production Email Provider Validation Guard
- **Original Audit Claim:** Missing live SMTP or SendGrid keys causes `EmailDeliveryService` to fall back to `MockEmailProviderAdapter` silently.
- **Affected Component:** `services/hyrrapp-notification-service/.../EmailDeliveryService.java`
- **Verified Status:** **CONFIRMED**
- **Evidence:** Source code shows default initialization includes `MockEmailProviderAdapter` as fallback without asserting that active profile is `test` or `dev`.
- **Current Impact & Severity:** **HIGH (P1)** — Risk of silent email loss in production if secrets are misconfigured.
- **Original Responsible Module:** Module 21 (Email Delivery) & Module 22 (Failover)
- **Remaining Remediation Action:** Add `@PostConstruct` startup validation asserting that if `prod` profile is active, live provider beans exist.
- **Acceptance Criteria:** Microservice aborts startup with an explicit configuration error if live credentials are missing in production.
- **Verification Method:** Unit test asserting application context failure under `prod` profile without provider credentials.
- **Dependencies:** Secret management setup (Module 07).

### FIND-NOTIF-005 — Frontend SSE Reconnection & HTTP Polling Fallback
- **Original Audit Claim:** Frontend `notifications.js` lacks fallback to polling if SSE connection drops.
- **Affected Component:** `frontend/app/user/notifications/notifications.js`
- **Verified Status:** **CONFIRMED**
- **Evidence:** `notifications.js` registers `EventSource` with standard `onerror` handler that merely attempts reconnect without falling back to periodic `GET /api/notifications` polling.
- **Current Impact & Severity:** **HIGH (P1)** — Real-time notification failure on restricted proxy/firewall networks.
- **Original Responsible Module:** Module 25 (Realtime Notifications & SSE)
- **Remaining Remediation Action:** Implement exponential backoff on SSE failure with fallback to 30-second interval polling after 3 consecutive failures.
- **Acceptance Criteria:** Frontend receives notifications even when WebSocket/SSE transport is blocked.
- **Verification Method:** Browser devtools network throttle / drop simulation.
- **Dependencies:** None.

### FIND-NOTIF-006 — Company Verification Notification Event Synchronization
- **Original Audit Claim:** 10 tests in `CompanyVerificationNotificationIntegrationTest` fail due to missing event triggers.
- **Affected Component:** `src/test/java/.../CompanyVerificationNotificationIntegrationTest.java`
- **Verified Status:** **CONFIRMED**
- **Evidence:** Surefire reports confirm 10 assertion failures (`Expecting actual not to be empty`) where verification event listeners did not populate the legacy database table.
- **Current Impact & Severity:** **HIGH (P1)** — Monolith regression in company verification notifications.
- **Original Responsible Module:** Module 20 (Administrative Workflows)
- **Remaining Remediation Action:** Reconcile asynchronous event publishing in company verification module with test listener await semantics.
- **Acceptance Criteria:** All 10 tests pass without timing out.
- **Verification Method:** `mvn test -Dtest=CompanyVerificationNotificationIntegrationTest`.
- **Dependencies:** Resolution of FIND-NOTIF-002.

### FIND-NOTIF-007 — Calendar & Interview Notification Workflow Assertions
- **Original Audit Claim:** 5 calendar notification tests fail due to reminder state mismatches.
- **Affected Component:** `src/test/java/.../CalendarNotificationAndReminderIntegrationTest.java`
- **Verified Status:** **CONFIRMED**
- **Evidence:** Surefire output shows `EntityNotFoundException: User not found with id: '8'` and `expected: SENT but was: RETRY_PENDING`.
- **Current Impact & Severity:** **HIGH (P1)** — Monolith calendar reminder regression.
- **Original Responsible Module:** Module 24 (Background Job Scheduling)
- **Remaining Remediation Action:** Reconcile mock user fixtures and asynchronous retry worker timing in calendar test suite.
- **Acceptance Criteria:** All 5 calendar reminder tests pass cleanly.
- **Verification Method:** `mvn test -Dtest=CalendarNotificationAndReminderIntegrationTest`.
- **Dependencies:** Resolution of FIND-NOTIF-002.

### FIND-NOTIF-008 — Monolith vs Microservice Notification Domain Duplication
- **Original Audit Claim:** Split-brain architecture between monolithic notification module and microservice.
- **Affected Component:** `src/main/java/com/hyrrapp/modules/notification`
- **Verified Status:** **CONFIRMED**
- **Evidence:** Monolith contains duplicate notification tables, entities, and services that overlap with `services/hyrrapp-notification-service`.
- **Current Impact & Severity:** **HIGH (P1)** — Dual maintenance overhead and potential duplicate notification dispatch.
- **Original Responsible Module:** Module 02 (Domain Boundaries) & Module 36 (Migration)
- **Remaining Remediation Action:** Decommission monolithic notification module following microservice cutover.
- **Acceptance Criteria:** Monolith retains zero direct notification delivery logic; delegates all notification generation to Kafka events.
- **Verification Method:** Static code analysis verifying zero direct notification repository imports in monolith controllers.
- **Dependencies:** Microservice production cutover (Module 36).

### FIND-NOTIF-009 — Timezone-Aware Notification Digest Scheduling
- **Original Audit Claim:** Weekly digest scheduler requires dynamic user timezone anchoring.
- **Affected Component:** `services/.../NotificationDigestService.java`
- **Verified Status:** **CONFIRMED**
- **Evidence:** Scheduler evaluates digests in batches at fixed server intervals without evaluating recipient timezone offsets against current UTC time.
- **Current Impact & Severity:** **MEDIUM (P2)** — Digests delivered at inconvenient local times for users in non-server timezones.
- **Original Responsible Module:** Module 23 (Quiet Hours & Digests)
- **Remaining Remediation Action:** Query user preferences by `(timezone_offset + current_utc_hour) % 24 == target_digest_hour`.
- **Acceptance Criteria:** Users in UTC-8 and UTC+5:30 receive digests at their configured local hour.
- **Verification Method:** Unit test validating timezone-staggered digest dispatches.
- **Dependencies:** None.

### FIND-NOTIF-010 — Distributed Scheduler Locking Standardization
- **Original Audit Claim:** Schedulers use manual Redis `SETNX` rather than declarative ShedLock annotations.
- **Affected Component:** `services/.../BackgroundJobSchedulerService.java`
- **Verified Status:** **CONFIRMED**
- **Evidence:** Implementation manually calls `stringRedisTemplate.opsForValue().setIfAbsent(...)` with explicit TTL checks.
- **Current Impact & Severity:** **MEDIUM (P2)** — Boilerplate code and edge-case handling for lock extensions.
- **Original Responsible Module:** Module 24 (Background Job Scheduling)
- **Remaining Remediation Action:** Integrate `shedlock-spring` and `shedlock-provider-redis-spring`.
- **Acceptance Criteria:** Declarative `@SchedulerLock(name = "...", lockAtMostFor = "PT5M")` replaces manual Redis template calls.
- **Verification Method:** Multi-instance concurrency test verifying single execution.
- **Dependencies:** Redis connection stability.

### FIND-NOTIF-011 — Dead-Letter Queue (DLQ) Replay Rate-Limiting
- **Original Audit Claim:** SRE replay endpoint lacks rate-limiting against rapid manual replays.
- **Affected Component:** `services/.../AdminBackgroundJobController.java`
- **Verified Status:** **CONFIRMED**
- **Evidence:** `POST /api/admin/background-jobs/dead-letter/{id}/replay` re-queues jobs without rate-limiting or duplicate replay cooldown.
- **Current Impact & Severity:** **MEDIUM (P2)** — An operator could trigger cascading delivery attempts on a persistent failure.
- **Original Responsible Module:** Module 24 (Background Jobs & Recovery)
- **Remaining Remediation Action:** Add cooldown check (`last_replayed_at > NOW() - INTERVAL '5 minutes'`) and rate-limit filter.
- **Acceptance Criteria:** Rapid consecutive replay requests return HTTP 429 Too Many Requests.
- **Verification Method:** Automated MockMvc replay test.
- **Dependencies:** None.

### FIND-NOTIF-012 — Automated VAPID Key Rotation Procedures
- **Original Audit Claim:** Web Push VAPID key rotation is manual without versioned key management.
- **Affected Component:** `services/.../BrowserPushNotificationService.java`
- **Verified Status:** **CONFIRMED**
- **Evidence:** Single static VAPID key pair bound via `application.yaml` properties without dual-key support during rotation.
- **Current Impact & Severity:** **MEDIUM (P2)** — Rotating keys invalidates active client push subscriptions immediately.
- **Original Responsible Module:** Module 25 (Web Push)
- **Remaining Remediation Action:** Support primary and secondary VAPID keys; sign with primary, verify incoming with both.
- **Acceptance Criteria:** Zero push delivery disruption during scheduled key rotation.
- **Verification Method:** Integration test with rotated VAPID key pair.
- **Dependencies:** None.

### FIND-NOTIF-013 — Notification Data Retention Batch Chunking
- **Original Audit Claim:** Bulk deletion of expired notifications deletes rows in a single unchunked transaction.
- **Affected Component:** `services/.../NotificationRetentionService.java`
- **Verified Status:** **CONFIRMED**
- **Evidence:** Deletion query executes `DELETE FROM notifications WHERE created_at < :cutoff` without `LIMIT` or chunking.
- **Current Impact & Severity:** **MEDIUM (P2)** — Risk of PostgreSQL row lock contention and WAL spikes in large tables.
- **Original Responsible Module:** Module 12 (Data Retention & Privacy)
- **Remaining Remediation Action:** Implement chunked batch deletion (e.g. 5,000 rows per batch with transaction commit between chunks).
- **Acceptance Criteria:** Purge executes in incremental batches without holding exclusive table locks.
- **Verification Method:** Database performance test simulating 100,000 expired rows.
- **Dependencies:** Database migration.

### FIND-NOTIF-014 — Frontend Dynamic Pagination Controls
- **Original Audit Claim:** Frontend notification client hardcodes limit of 20 without dynamic pagination.
- **Affected Component:** `frontend/app/user/notifications/notifications.api.js`
- **Verified Status:** **CONFIRMED**
- **Evidence:** `notifications.api.js` queries `?page=0&size=20`; UI lacks "Load More" or pagination page buttons.
- **Current Impact & Severity:** **MEDIUM (P2)** — Users cannot view notifications beyond the initial 20.
- **Original Responsible Module:** Module 14 (API Contract) & Module 23 (Inbox UI)
- **Remaining Remediation Action:** Add infinite scroll or "Load More" button updating `page` parameter in UI.
- **Acceptance Criteria:** User can paginate through historical notification archive.
- **Verification Method:** Frontend UI manual/e2e test.
- **Dependencies:** None.

### FIND-NOTIF-015 — Messaging Infrastructure Contract Consistency
- **Original Audit Claim:** Messaging service POM declares Kafka dependencies while notification uses Redis Pub/Sub.
- **Affected Component:** `services/hyrrapp-messaging-service/pom.xml`
- **Verified Status:** **CONFIRMED**
- **Evidence:** `services/hyrrapp-messaging-service` includes `spring-kafka`, but `hyrrapp-notification-service` is currently wired to Redis and in-memory event consumers.
- **Current Impact & Severity:** **MEDIUM (P2)** — Architectural divergence during microservices migration.
- **Original Responsible Module:** Module 09 (Broker Security) & Module 36 (Messaging Reliability)
- **Remaining Remediation Action:** Formalize Kafka event adapters in `hyrrapp-notification-service` alongside Redis Pub/Sub fallback.
- **Acceptance Criteria:** Notification service can consume domain events from Kafka topic `hyrrapp.domain.events`.
- **Verification Method:** Testcontainers Kafka integration test.
- **Dependencies:** Kafka cluster readiness (Module 09 / Module 36).

### FIND-NOTIF-016 — Production Redis Cluster Connection Pool Sizing
- **Original Audit Claim:** `application-prod.yaml` lacks explicit connection pool sizing for Redis clusters.
- **Affected Component:** `services/.../application-prod.yaml`
- **Verified Status:** **CONFIRMED**
- **Evidence:** Production configuration uses default Lettuce connection settings without configuring `lettuce.pool.max-active`, `max-idle`, or connection timeouts.
- **Current Impact & Severity:** **MEDIUM (P2)** — Potential connection exhaustion during high-throughput SSE stream ticket generation.
- **Original Responsible Module:** Module 37 (Distributed Caching)
- **Remaining Remediation Action:** Add explicit Lettuce pool configuration (`max-active: 50`, `max-idle: 10`, `min-idle: 5`, `timeout: 2000ms`).
- **Acceptance Criteria:** Connection pool parameters successfully bind to RedisProperties on startup.
- **Verification Method:** Configuration binding unit test.
- **Dependencies:** None.

### FIND-NOTIF-017 — Email DNS Operations Runbook Completeness
- **Original Audit Claim:** Operational runbook lacks step-by-step DKIM key rotation procedure.
- **Affected Component:** `docs/architecture/module-21-operational-runbook.md`
- **Verified Status:** **CONFIRMED**
- **Evidence:** Runbook outlines SPF/DMARC checks but omits DKIM DNS record publication and dual-selector transition steps.
- **Current Impact & Severity:** **LOW (P3)** — Operational friction during periodic email security audits.
- **Original Responsible Module:** Module 21 (Email Delivery & DNS)
- **Remaining Remediation Action:** Append 2-selector (selector1/selector2) DKIM rotation procedure to runbook.
- **Acceptance Criteria:** Runbook contains documented, copy-pasteable DNS TXT record guidelines.
- **Verification Method:** Documentation peer review.
- **Dependencies:** None.

### FIND-NOTIF-018 — Email Template JPA Model Attribute Pruning
- **Original Audit Claim:** Legacy template tag attributes remain in `EmailStudioTemplate`.
- **Affected Component:** `services/.../EmailStudioTemplate.java`
- **Verified Status:** **CONFIRMED**
- **Evidence:** Entity contains unused legacy fields (`legacyTag`, `externalReference`) from prototype phase.
- **Current Impact & Severity:** **LOW (P3)** — Minor technical debt; zero runtime impact.
- **Original Responsible Module:** Module 19 (Email Template Studio)
- **Remaining Remediation Action:** Deprecate and safely remove legacy fields in next schema migration.
- **Acceptance Criteria:** Clean entity model without dead attributes.
- **Verification Method:** Code inspection.
- **Dependencies:** Database migration.

### FIND-NOTIF-019 — Monolith Legacy Notification Logging Privacy
- **Original Audit Claim:** Monolith logs raw email addresses in TRACE level.
- **Affected Component:** `src/main/java/.../LegacyNotificationService.java`
- **Verified Status:** **CONFIRMED**
- **Evidence:** Monolith contains `log.trace("Dispatching email to: " + email)`. In contrast, the microservice applies `maskEmail()`.
- **Current Impact & Severity:** **LOW (P3)** — Potential PII exposure if TRACE logging is inadvertently enabled in monolith.
- **Original Responsible Module:** Module 15 (Security & Consent)
- **Remaining Remediation Action:** Apply PII masking to legacy monolith logger or retire monolith service.
- **Acceptance Criteria:** Zero raw email strings emitted at any log level.
- **Verification Method:** Log inspection under TRACE level.
- **Dependencies:** None.

### FIND-NOTIF-020 — PostgreSQL Push-Endpoint Column Data Type
- **Original Audit Claim:** Schema defines `VARCHAR(1024)` instead of `TEXT` for browser push endpoints.
- **Affected Component:** `services/.../schema.sql`
- **Verified Status:** **CONFIRMED**
- **Evidence:** `browser_push_subscriptions.endpoint` is typed as `VARCHAR(1024)`. Some browser vendors (e.g. future Web Push specifications) may exceed 1024 characters.
- **Current Impact & Severity:** **LOW (P3)** — Theoretical boundary overflow for oversized push endpoints.
- **Original Responsible Module:** Module 25 (Web Push)
- **Remaining Remediation Action:** Change column type to `TEXT` in Flyway migration script.
- **Acceptance Criteria:** Table accepts endpoints exceeding 1024 characters without truncation.
- **Verification Method:** Integration test with 2048-character mock endpoint URL.
- **Dependencies:** Database migration.

### FIND-NOTIF-021 — Architecture Documentation Formatting Consistency
- **Original Audit Claim:** Minor markdown formatting variances exist across Module 11-25 architecture docs.
- **Affected Component:** `docs/architecture/`
- **Verified Status:** **PARTIALLY CONFIRMED**
- **Evidence:** Minor differences in table formatting across verification matrices. Content and verification criteria are intact.
- **Current Impact & Severity:** **INFO (P3)** — Cosmestic documentation consistency.
- **Original Responsible Module:** Cross-Cutting Documentation
- **Remaining Remediation Action:** Standardize heading and table styling during scheduled documentation cleanup.
- **Acceptance Criteria:** Consistent markdown linting across all module docs.
- **Verification Method:** Markdown linter check.
- **Dependencies:** None.

### FIND-NOTIF-022 — Notification Service Maven Compiler Plugin Redundancy
- **Original Audit Claim:** Notification service POM explicitly defines `maven-compiler-plugin` target 21, which is redundant with parent POM.
- **Affected Component:** `services/hyrrapp-notification-service/pom.xml`
- **Verified Status:** **PARTIALLY CONFIRMED**
- **Evidence:** Explicit plugin configuration exists in child POM. While redundant, it serves as an explicit safeguard for standalone Maven executions (`mvn -f services/hyrrapp-notification-service/pom.xml`).
- **Current Impact & Severity:** **INFO (P3)** — Intentional safeguard; non-defective.
- **Original Responsible Module:** Module 03 (Independent Build System)
- **Remaining Remediation Action:** Retain explicit target 21 as defensive build configuration for autonomous microservice builds.
- **Acceptance Criteria:** Build compiles with debug target 21 both inside reactor and standalone.
- **Verification Method:** `mvn clean compile` standalone.
- **Dependencies:** None.
