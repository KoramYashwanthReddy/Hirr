# Module 01: Implementation Dependency Plan & Remediation Roadmap

**Document Reference:** `HIRR-NOTIF-MOD-01-DEPENDENCY-PLAN`  
**Module Identifier:** `Module 01` (Fixed 50-Module Roadmap)  
**Baseline Git Commit:** `5bcd6c9537afb2a2c45b11b0eee4bdf725adf33c`  
**Audit Timestamp:** October 31, 2026 — 20:55 IST  

---

## 1. Dependency Graph & Implementation Phasing

Remediation and subsequent module execution must proceed in strict dependency order across four successive phases.

```
+-----------------------------------------------------------------------------------------+
| Phase 1: P0 Critical Stabilization (Immediate Baseline Integrity)                       |
|   ├── Step 1.1: Git Working Tree Preservation (Stage & Commit 100 Untracked Files)     |
|   └── Step 1.2: Monolith Test Teardown Fix (Resolve CALENDAR_REMINDERS FK Violation)    |
+--------------------------------------------+--------------------------------------------+
                                             |
                                             ▼
+-----------------------------------------------------------------------------------------+
| Phase 2: P1 Service Cutover & Operational Guards                                         |
|   ├── Step 2.1: Gateway Route Cutover (Enable cutoverNotification=true)                 |
|   ├── Step 2.2: Production Email Provider Startup Guard (Block mock provider in prod)   |
|   └── Step 2.3: Frontend SSE Reconnection Polling Fallback                              |
+--------------------------------------------+--------------------------------------------+
                                             |
                                             ▼
+-----------------------------------------------------------------------------------------+
| Phase 3: P2 Resiliency & Platform Hardening                                              |
|   ├── Step 3.1: ShedLock Distributed Locking Integration                                 |
|   ├── Step 3.2: User-Timezone Aware Weekly Digest Scheduling                             |
|   ├── Step 3.3: Dead-Letter Queue (DLQ) Replay Rate-Limiting                             |
|   ├── Step 3.4: Data Retention Batch Chunking (Prevent PostgreSQL lock escalation)       |
|   └── Step 3.5: Redis Lettuce Connection Pool Tuning                                     |
+--------------------------------------------+--------------------------------------------+
                                             |
                                             ▼
+-----------------------------------------------------------------------------------------+
| Phase 4: P3 Ecosystem Evolution & Monolith Retirement (Modules 36–50)                    |
|   ├── Step 4.1: Kafka Message Broker Integration (Module 36)                             |
|   ├── Step 4.2: Monolithic Notification Package Decommissioning                          |
|   └── Step 4.3: End-to-End Regression & Production Readiness (Modules 38–40)            |
+-----------------------------------------------------------------------------------------+
```

---

## 2. Granular Step-by-Step Execution Sequence

### Phase 1: P0 Critical Stabilization
1. **Step 1.1 — Git Working Tree Preservation (`FIND-NOTIF-001`):**
   - **Prerequisite:** Explicit user authorization to stage and commit.
   - **Actions:**
     - Execute `git add services/hyrrapp-notification-service/`.
     - Execute `git add docs/architecture/`.
     - Commit under message: `feat(notification): Modules 11-25 notification and email microservice baseline`.
   - **Verification Gate:** `git status` reports zero untracked notification files.
2. **Step 1.2 — Monolith Test Teardown Resolution (`FIND-NOTIF-002`):**
   - **Prerequisite:** Working tree preserved.
   - **Actions:**
     - In `src/test/java/.../NotificationDeliveryWorkflowIntegrationTest.java`, inject `CalendarReminderRepository` and invoke `calendarReminderRepository.deleteAll()` before `userRepository.deleteAll()`.
   - **Verification Gate:** `mvn test -Dtest=NotificationDeliveryWorkflowIntegrationTest` exits with `BUILD SUCCESS` (code 0).

---

### Phase 2: P1 Service Cutover & Operational Guards
1. **Step 2.1 — Gateway Route Cutover Activation (`FIND-NOTIF-003`):**
   - **Prerequisite:** Phase 1 complete; microservice verified running on port 8082.
   - **Actions:**
     - In `services/hyrrapp-gateway/src/main/resources/application.yaml`, set `gateway.cutover-notification: ${GATEWAY_CUTOVER_NOTIFICATION:true}`.
   - **Verification Gate:** Outbound HTTP request through Gateway to `/api/notifications/unread-count` returns `200 OK` from microservice.
2. **Step 2.2 — Production Email Provider Validation (`FIND-NOTIF-004`):**
   - **Actions:**
     - Add `@PostConstruct` in `EmailDeliveryService` that throws `IllegalStateException` on startup if `activeProfiles.contains("prod")` and zero live providers are configured.
   - **Verification Gate:** Microservice startup fails if executed under `-Dspring.profiles.active=prod` without SMTP or SendGrid keys.
3. **Step 2.3 — Frontend SSE Reconnection Polling Fallback (`FIND-NOTIF-005`):**
   - **Actions:**
     - In `frontend/app/user/notifications/notifications.js`, register reconnection retry counter; trigger 30-second polling fallback upon 3 consecutive SSE errors.
   - **Verification Gate:** Notification count updates in UI even when browser blocks EventSource transport.

---

### Phase 3: P2 Resiliency & Platform Hardening
1. **Step 3.1 — ShedLock Integration (`FIND-NOTIF-010`):**
   - Add `shedlock-spring` to `services/hyrrapp-notification-service/pom.xml`.
   - Replace manual Redis `SETNX` code in `BackgroundJobSchedulerService` with `@SchedulerLock`.
2. **Step 3.2 — Timezone-Aware Digest Scheduling (`FIND-NOTIF-009`):**
   - Query user preferences dynamically using recipient timezone offsets to dispatch digests at user local time.
3. **Step 3.3 — Retention Batch Chunking (`FIND-NOTIF-013`):**
   - Modify `NotificationRetentionService` to execute deletions in batches of 5,000 rows.
4. **Step 3.4 — Redis Production Pool Sizing (`FIND-NOTIF-016`):**
   - Update `application-prod.yaml` with Lettuce pool connection sizing (`max-active: 50`, `max-idle: 10`).

---

### Phase 4: P3 Ecosystem Evolution & Monolith Retirement
1. **Step 4.1 — Monolithic Code Decommissioning (`FIND-NOTIF-008`):**
   - Following 14 days of error-free production telemetry on the microservice, deprecate and delete `src/main/java/com/hyrrapp/modules/notification`.
   - Remove legacy notification database tables from monolithic schema.

---

## 3. Rollback & Contingency Plan

If unexpected failures occur during or after microservice cutover:
1. **Instant Gateway Reversion (Under 5 Seconds):**  
   Set `gateway.cutover-notification: false` via Spring Boot Actuator `/actuator/env` or container environment variable update. All notification traffic immediately reverts to the monolithic endpoints.
2. **Database Isolation Safety:**  
   The microservice uses a completely isolated schema (`notification_db`). Reverting traffic to the monolith does not corrupt monolithic tables.
