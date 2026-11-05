# Report 10 — Remediation Plan

**Document ID:** HIRR-AUDIT-NOTIF-10  
**Target Ecosystem:** HirrApp Notification & Email Microservices Ecosystem  
**Audit Scope:** Prioritized, Dependency-Ordered Remediation Roadmap  
**Date of Audit:** October 31, 2026  
**Auditor Lead:** Principal Software Architect & Release Engineer  

---

## 1. Remediation Strategy & Workstream Phases

Remediation must proceed in strict dependency order across four distinct workstreams.

```
[Phase 1: P0 Stabilization] ──▶ [Phase 2: P1 Cutover & Config] ──▶ [Phase 3: P2 Hardening] ──▶ [Phase 4: P3 Decommission]
  - Track Untracked Files         - Gateway Route Cutover           - ShedLock Integration        - Monolith Code Pruning
  - Fix Monolith Test FK          - Prod Provider Assertion         - SSE Polling Fallback        - Archiving Legacy Docs
```

---

## 2. Granular Workstream Breakdown

### Workstream 1: P0 Critical Stabilization (Immediate)
1. **Action 1.1 — Git Working Tree Preservation (FIND-NOTIF-001):**
   - Stage all 100 untracked files in `services/hyrrapp-notification-service/`.
   - Stage all architecture documentation files under `docs/architecture/module-11` to `module-25`.
   - Commit changes with message: `feat(notification): Modules 11-25 notification and email microservice implementation`.
   - **Acceptance Criteria:** `git status` reports clean working directory for notification service.
2. **Action 1.2 — Monolith Test FK Teardown Correction (FIND-NOTIF-002):**
   - In `src/test/java/.../NotificationDeliveryWorkflowIntegrationTest.java`, modify `@BeforeEach setUp()`:
     ```java
     @Autowired private CalendarReminderRepository calendarReminderRepository;
     
     @BeforeEach
     void setUp() {
         notificationRepository.deleteAll();
         calendarReminderRepository.deleteAll(); // Prevent FK constraint violation
         userRepository.deleteAll();
     }
     ```
   - **Acceptance Criteria:** `mvn test -Dtest=NotificationDeliveryWorkflowIntegrationTest` exits with code `0`.

---

### Workstream 2: P1 Service Cutover & Gateway Activation
1. **Action 2.1 — Gateway Route Cutover Verification (FIND-NOTIF-003):**
   - Configure `application-prod.yaml` in `services/hyrrapp-gateway`:
     ```yaml
     gateway:
       cutover-notification: true
     ```
   - Verify that incoming requests to `/api/notifications/**` route to `http://notification-service:8082`.
   - **Acceptance Criteria:** `GatewayRouteInventoryAndCompatibilityTest` confirms notification routes active.
2. **Action 2.2 — Production Email Provider Guard (FIND-NOTIF-004):**
   - Implement `@PostConstruct` in `EmailDeliveryService` asserting that if `activeProfiles.contains("prod")`, `activeProviders.stream().noneMatch(p -> p instanceof MockEmailProviderAdapter)`.
   - **Acceptance Criteria:** Microservice aborts startup with clear error message if credentials are missing in production.

---

### Workstream 3: P2 Reliability Hardening
1. **Action 3.1 — ShedLock Migration (FIND-NOTIF-010):**
   - Add `shedlock-spring` and `shedlock-provider-redis-spring` to `hyrrapp-notification-service/pom.xml`.
   - Replace manual Redis `SETNX` code in `BackgroundJobSchedulerService` with `@Scheduled` + `@SchedulerLock`.
2. **Action 3.2 — Frontend Fallback Polling (FIND-NOTIF-005):**
   - Update `frontend/app/user/notifications/notifications.js` with exponential backoff on SSE errors and automatic fallback to 30-second polling.

---

### Workstream 4: P3 Monolithic Deprecation & Cleanup
1. **Action 4.1 — Monolith Notification Decommissioning (FIND-NOTIF-008):**
   - Following 14 days of successful production operation of the microservice, deprecate monolithic package `com.hyrrapp.modules.notification`.
   - Replace monolithic notification controllers with HTTP 301 redirects or gateway delegators.

---

## 3. Rollback & Contingency Plan

If unexpected failures occur following the microservice cutover:
1. **Instant Gateway Reversion:**  
   Update gateway property `gateway.cutover-notification=false` via runtime actuator refresh or environment redeploy. All notification traffic immediately reverts to the monolithic endpoints.
2. **Database State Preservation:**  
   The microservice maintains its own independent schema. Reverting gateway traffic does not corrupt the monolithic database.
