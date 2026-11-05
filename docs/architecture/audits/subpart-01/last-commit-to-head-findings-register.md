# Report 9 — Findings Register

**Document ID:** HIRR-AUDIT-NOTIF-09  
**Target Ecosystem:** HirrApp Notification & Email Microservices Ecosystem  
**Audit Scope:** Comprehensive Register of Categorized Findings  
**Date of Audit:** October 31, 2026  
**Auditor Lead:** Principal Software Architect & QA Lead  

---

## 1. Findings Register Overview

This register documents all 22 distinct findings identified during the implementation audit across Categories A through G.

| Finding ID | Category | Severity | Priority | Component / File | Summary Description |
| :--- | :---: | :---: | :---: | :--- | :--- |
| **FIND-NOTIF-001** | Cat B | **CRITICAL** | **P0** | `services/hyrrapp-notification-service` | 100 microservice files reside in untracked Git status (`??`) |
| **FIND-NOTIF-002** | Cat C | **CRITICAL** | **P0** | `src/test/java/.../NotificationDeliveryWorkflowIntegrationTest` | Monolith test teardown violates `CALENDAR_REMINDERS` foreign key constraint |
| **FIND-NOTIF-003** | Cat B | **HIGH** | **P1** | `services/hyrrapp-gateway/.../GatewayProperties.java` | Gateway cutover toggle `cutoverNotification` defaults to `false` |
| **FIND-NOTIF-004** | Cat F | **HIGH** | **P1** | `services/hyrrapp-notification-service/.../EmailDeliveryService` | Production SMTP / SendGrid credentials default to mock provider if unset |
| **FIND-NOTIF-005** | Cat A | **HIGH** | **P1** | `frontend/app/user/notifications/notifications.js` | Frontend lacks fallback to polling if SSE connection is rejected |
| **FIND-NOTIF-006** | Cat C | **HIGH** | **P1** | `src/test/java/.../CompanyVerificationNotificationIntegrationTest` | 10 monolithic notification test assertions fail due to missing event triggers |
| **FIND-NOTIF-007** | Cat C | **HIGH** | **P1** | `src/test/java/.../CalendarNotificationAndReminderIntegrationTest` | 5 monolithic calendar notification tests fail due to missing entity mocks |
| **FIND-NOTIF-008** | Cat E | **HIGH** | **P1** | `src/main/java/com/hyrrapp/modules/notification` | Split-brain architecture: Monolithic notification module duplicates microservice |
| **FIND-NOTIF-009** | Cat B | **MEDIUM** | **P2** | `services/hyrrapp-notification-service/.../NotificationDigestService` | Weekly digest cron schedule requires configurable user timezone anchoring |
| **FIND-NOTIF-010** | Cat E | **MEDIUM** | **P2** | `services/hyrrapp-notification-service/.../BackgroundJobSchedulerService` | Distributed locking relies on custom Redis template rather than declarative ShedLock |
| **FIND-NOTIF-011** | Cat A | **MEDIUM** | **P2** | `services/hyrrapp-notification-service/.../AdminBackgroundJobController` | DLQ replay endpoint lacks rate-limiting against rapid manual replays |
| **FIND-NOTIF-012** | Cat B | **MEDIUM** | **P2** | `services/hyrrapp-notification-service/.../BrowserPushNotificationService` | VAPID key rotation procedure is manual without automated key versioning |
| **FIND-NOTIF-013** | Cat D | **MEDIUM** | **P2** | `services/hyrrapp-notification-service/.../NotificationRetentionService` | Bulk deletion of expired notifications lacks batch chunking limits (risks lock escalation) |
| **FIND-NOTIF-014** | Cat A | **MEDIUM** | **P2** | `frontend/app/user/notifications/notifications.api.js` | API client hardcodes default page size of 20 without dynamic pagination controls |
| **FIND-NOTIF-015** | Cat E | **MEDIUM** | **P2** | `services/hyrrapp-messaging-service/pom.xml` | Messaging service POM defines Kafka dependencies while notification uses Redis pub/sub |
| **FIND-NOTIF-016** | Cat F | **MEDIUM** | **P2** | `services/hyrrapp-notification-service/.../application-prod.yaml` | Production config missing connection pool tuning parameters for Redis Sentinel/Cluster |
| **FIND-NOTIF-017** | Cat D | **LOW** | **P3** | `docs/architecture/module-21-operational-runbook.md` | Runbook missing step-by-step instructions for DNS DKIM/DMARC certificate renewal |
| **FIND-NOTIF-018** | Cat G | **LOW** | **P3** | `services/hyrrapp-notification-service/.../EmailStudioTemplate.java` | Deprecated legacy template tag attributes retained in JPA model |
| **FIND-NOTIF-019** | Cat C | **LOW** | **P3** | `src/main/java/com/hyrrapp/modules/notification/.../LegacyNotificationService` | Monolith service logs raw recipient email addresses in TRACE log level |
| **FIND-NOTIF-020** | Cat F | **LOW** | **P3** | `services/hyrrapp-notification-service/.../schema.sql` | PostgreSQL H2 compatibility script uses `VARCHAR(1024)` instead of `TEXT` for push endpoints |
| **FIND-NOTIF-021** | Cat G | **INFO** | **P3** | `docs/architecture/module-11-to-25` | Minor markdown formatting variance across architectural verification matrices |
| **FIND-NOTIF-022** | Cat G | **INFO** | **P3** | `services/hyrrapp-notification-service/pom.xml` | Maven compiler plugin explicit target level redundant with root parent definition |

---

## 2. Detailed Findings Register

### FIND-NOTIF-001 (Category B — Incomplete / Untracked Code)
- **Severity:** CRITICAL | **Priority:** P0
- **Affected Path:** `services/hyrrapp-notification-service/`
- **Description:** 100 new Java classes, resources, and tests in the notification microservice are currently untracked (`??`) in Git.
- **Root Cause:** Implementation of Modules 11 through 25 occurred in the working tree without an atomic Git stage/commit.
- **Risk:** High vulnerability to accidental data loss during Git branching, stash, or clean operations.
- **Remediation:** Stage and commit all 100 untracked files under a dedicated Module 11-25 milestone commit.

### FIND-NOTIF-002 (Category C — Pre-Existing Defect)
- **Severity:** CRITICAL | **Priority:** P0
- **Affected Path:** `src/test/java/.../NotificationDeliveryWorkflowIntegrationTest.java`
- **Description:** Monolithic test teardown fails with SQL referential integrity violation on `CALENDAR_REMINDERS(USER_ID)`.
- **Root Cause:** Monolith tests execute in a shared database where `calendar_reminders` rows reference users created in earlier test suites. `userRepository.deleteAll()` triggers foreign key constraint violation.
- **Risk:** Blocks clean build and CI/CD verification of the monolithic application.
- **Remediation:** Update monolith test `@BeforeEach` to invoke `calendarReminderRepository.deleteAll()` prior to `userRepository.deleteAll()`.

### FIND-NOTIF-003 (Category B — Configuration Gap)
- **Severity:** HIGH | **Priority:** P1
- **Affected Path:** `services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayProperties.java`
- **Description:** `gateway.cutover-notification` is hardcoded to default to `false`.
- **Root Cause:** Intentional canary guard during development.
- **Risk:** In deployed environments, traffic sent to the API Gateway continues routing to the monolith instead of the new microservice.
- **Remediation:** Set `HIRR_GATEWAY_CUTOVER_NOTIFICATION=true` in environment configuration upon microservice deployment.

### FIND-NOTIF-004 (Category F — External Environmental Dependency)
- **Severity:** HIGH | **Priority:** P1
- **Affected Path:** `services/hyrrapp-notification-service/src/main/java/.../EmailDeliveryService.java`
- **Description:** Service falls back to `MockEmailProviderAdapter` if live SMTP or SendGrid keys are absent.
- **Root Cause:** Developer convenience fallback to allow offline testing.
- **Risk:** If production environment variables are misnamed or absent, emails appear delivered in database records but are discarded by the mock provider.
- **Remediation:** Add startup health check asserting that in `prod` profile, at least one live provider adapter is successfully initialized.

### FIND-NOTIF-005 (Category A — Regressive Feature)
- **Severity:** HIGH | **Priority:** P1
- **Affected Path:** `frontend/app/user/notifications/notifications.js`
- **Description:** Frontend establishes EventSource SSE connection but has no fallback to periodic HTTP polling if the browser or corporate firewall terminates SSE.
- **Root Cause:** Initial implementation assumed uninterrupted SSE connectivity.
- **Risk:** Users on restricted proxy networks fail to receive real-time updates.
- **Remediation:** Implement automatic fallback to 30-second polling if SSE connection drops three consecutive times.
