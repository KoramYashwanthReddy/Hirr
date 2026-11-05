# Module 01: Notification Ecosystem Audit, Git Change Inventory & Implementation Baseline

**Document Reference:** `HIRR-NOTIF-MOD-01-BASELINE`  
**Module Identifier:** `Module 01` (Fixed 50-Module Roadmap)  
**Target Subsystems:** `services/hyrrapp-notification-service`, `services/hyrrapp-gateway`, `services/hyrrapp-messaging-service`, `frontend/app/user/notifications/`, `src/main/java/com/hyrrapp/modules/notification/`  
**Audit Baseline Commit:** `5bcd6c9537afb2a2c45b11b0eee4bdf725adf33c`  
**Current Branch:** `main` (tracking `origin/main`)  
**Audit Timestamp:** October 31, 2026 — 20:55 IST  
**Auditor Lead:** Principal Software Architect, Senior Java 21 / Spring Boot Microservices Specialist, Database Reliability Engineer, Application Security Engineer, Enterprise QA Lead  
**Execution Mode:** STRICTLY NON-DESTRUCTIVE — Read-only forensics, working tree preservation, zero unauthorized staging/commits, PostgreSQL port 5432 preserved  

---

## 1. Executive Summary

Module 01 establishes an authoritative, forensic, evidence-backed implementation baseline for the **HirrApp Notification & Email Microservices ecosystem**. This baseline reconciles the October 31, 2026 audit report against the actual, verified repository working tree.

### Core Verified Facts:
1. **Repository Identity & Baseline:**  
   - Repository Root: `D:/Projects/Full Stack/Java/careertrack-backend/careertrack-backend`
   - Active Branch: `main` tracking `origin/main` (cleanly aligned with remote).
   - Current Commit: `5bcd6c9537afb2a2c45b11b0eee4bdf725adf33c` (`5bcd6c95`).
   - Latest Commit Subject: `Applicaions completed and included in the subscrition model as well.`
   - Staged Git Changes: `0` files (Clean index).
   - Unstaged Tracked Changes in Repo: `105` files.
   - Total Untracked Files in Repo: `531` items.
2. **Notification Ecosystem Inventory Reconciliation:**  
   - Total Notification, Email, and Messaging items: **185 files**.
   - `services/hyrrapp-notification-service`: **135 files** (35 tracked modified `M`, 100 untracked `??`).
   - `docs/architecture/`: **38 primary notification architecture specifications** (113 total docs across Modules 11–25).
   - `frontend/app/user/notifications/`: **6 files** (Vanilla JavaScript, HTML, CSS API client).
   - `services/hyrrapp-messaging-service/pom.xml`: **1 file** (Tracking message broker configuration).
   - `src/` (Monolith Root): **5 files** (Legacy controllers, repositories, and integration tests).
3. **Microservice Autonomous Health (VERIFIED COMPLETE):**  
   - The standalone microservice at `services/hyrrapp-notification-service` compiles cleanly under Java 21 LTS (`debug target 21`).
   - Test execution via `mvnw.cmd test -f services/pom.xml -pl hyrrapp-notification-service` executes **141 tests across 18 test suites with 0 failures, 0 errors, and 0 skipped (100% PASS)**.
   - Modules 11 through 25 are functionally implemented, decoupled from monolithic JPA entities, and use scalar recipient IDs (`Long userId`, `String tenantId`).
4. **Primary Risks & Roadblocks (Reconciled from 22 Findings):**  
   - **Risk 1 (P0 / FIND-NOTIF-001):** 100 microservice files reside in untracked Git status (`??`). An accidental `git clean -fd` or branch reset would destroy critical production implementations.
   - **Risk 2 (P0 / FIND-NOTIF-002):** Monolith notification tests (`mvnw.cmd test -Dtest=*Notification*Test`) fail (13 failures, 8 errors) due to an environmental database teardown foreign key constraint violation (`CALENDAR_REMINDERS(USER_ID) REFERENCES USERS(ID)`).
   - **Risk 3 (P1 / FIND-NOTIF-003):** API Gateway (`services/hyrrapp-gateway`) has notification routes registered for `http://localhost:8082`, but cutover toggle `gateway.cutover-notification` defaults to `false`.
   - **Risk 4 (P1 / FIND-NOTIF-004):** `EmailDeliveryService` defaults to `MockEmailProviderAdapter` if live SMTP/SendGrid credentials are not configured, risking silent blackholing of emails in production.

---

## 2. Repository Identity & Git Telemetry

### 2.1 Verified Git Commands & Output
```text
$ git rev-parse --show-toplevel
D:/Projects/Full Stack/Java/careertrack-backend/careertrack-backend

$ git rev-parse HEAD
5bcd6c9537afb2a2c45b11b0eee4bdf725adf33c

$ git branch -vv
* main 5bcd6c95 [origin/main] Applicaions completed and included in the subscrition model as well.

$ git diff --cached --stat
(0 files staged)

$ git status --short (Summary)
Total tracked modified: 105 files
Total untracked files: 531 files
```

### 2.2 Working Tree Preservation Invariant
In accordance with Section 4.2 mandatory preservation rules:
- Zero files have been cleaned (`git clean` was strictly forbidden).
- Zero files have been reset or checked out (`git reset --hard` and `git restore` were not run).
- Zero files have been staged or committed (`git add` and `git commit` were not run).
- All 100 untracked notification files remain preserved and byte-for-byte intact on disk.

---

## 3. Architecture Overview & Subsystem State

```
                      +-----------------------------+
                      |      Client Browsers        |
                      | (HTML, Vanilla JS, SSE/Push)|
                      +--------------+--------------+
                                     |
                                     ▼
                      +-----------------------------+
                      |   HirrApp API Gateway       |
                      |   (Port 8080 / Gateway)     |
                      +--------------+--------------+
                                     |
              +----------------------+----------------------+
              |                                             |
              | (cutoverNotification = false)               | (cutoverNotification = true)
              ▼                                             ▼
+-----------------------------+               +-------------------------------+
| Legacy Monolith Notification|               | Hyrap Notification Service    |
| (com.hyrrapp.modules.       |               | (Port 8082, Independent DB)   |
|  notification)              |               +---------------+---------------+
|  - Relational User Coupling |                               |
|  - FK Teardown Conflicts    |                               ├── REST Controllers (10)
+-----------------------------+                               ├── Delivery Adapters (SMTP,
                                                              │   SendGrid, Mock)
                                                              ├── Redis Ephemeral Tickets (SSE)
                                                              ├── Consumer Inbox (Idempotency)
                                                              └── Background Schedulers (5 jobs)
```

### 3.1 Services / hyrrapp-notification-service
- **Port:** Configured for `8082` (`server.port: ${NOTIFICATION_SERVICE_PORT:8082}`).
- **Data Isolation:** Uses dedicated database schema (`notification_db`) via `schema.sql`. Zero cross-service JPA joins or foreign key constraints to the `users` table.
- **Reactor Alignment:** Inherits from `services/pom.xml` (`hyrrapp-services-aggregator`). Independent build targets compile cleanly with `mvnw.cmd -f services/pom.xml -pl hyrrapp-notification-service`.

### 3.2 Services / hyrrapp-gateway
- **Routing Configuration:** `GatewayRouteRegistry.java` routes `/api/notifications/**`, `/api/v1/notifications/**`, `/api/notification-preferences/**`, `/api/admin/notification-deliveries/**`, and `/internal/v1/notifications/**` to the `"notification"` service (`http://localhost:8082`).
- **Canary Guard:** Enabled only when `properties.isCutoverNotification()` is `true`. Defaults to `false` in `GatewayProperties.java`.

### 3.3 Services / hyrrapp-messaging-service
- **Configuration:** Defines Kafka producer/consumer dependencies in `pom.xml`.
- **Runtime Reality:** The notification service currently executes using Redis Pub/Sub and in-memory event queues (`NotificationDomainEventConsumer`). Full Kafka cluster integration is scheduled under Module 36.

### 3.4 Monolith Legacy State (`src/main/java/com/hyrrapp/modules/notification`)
- **Coupling:** Direct `@ManyToOne User user` entity mappings persist in legacy entities.
- **Test Fragility:** Monolith integration tests fail due to cascading foreign key violations against `CALENDAR_REMINDERS` during user deletion.

---

## 4. Current Implementation State across 50-Module Roadmap

| Roadmap Phase | Module Range | Focus Domain | Current Baseline Status |
| :--- | :---: | :--- | :--- |
| **Phase 1** | M01–M10 | Edge, Security & Platform Foundations | **PARTIALLY_COMPLETE** (Gateway & Auth built; Config & Reliability need verification) |
| **Phase 2** | M11–M25 | Auxiliary Satellites & Notification Ecosystem | **VERIFIED_COMPLETE** (141/141 tests pass; 100 untracked files require preservation/commit) |
| **Phase 3** | M26–M40 | Commercial Platform, Billing & Core Extraction | **PARTIALLY_COMPLETE** (Billing/Entitlements M26–M30 built; Recs M31–M32 built; Schedulers M33–M35 built; M36–M40 ongoing) |
| **Phase 4** | M41–M50 | Ecosystem, Scale & Monolith Retirement | **NOT_IMPLEMENTED** (Scheduled for post-extraction cutover) |

---

## 5. Major Operational & Architecture Risks

1. **Catastrophic Untracked File Deletion (CRITICAL / P0):**  
   100 files implementing Modules 11–25 are uncommitted. Immediate priority: Git staging and commit authorization.
2. **Monolith Build Failure (CRITICAL / P0):**  
   Monolith test teardown failure prevents automated CI/CD gating from passing on root `mvn test`.
3. **Gateway Routing Black-Hole (HIGH / P1):**  
   Traffic directed to `/api/notifications/**` fails to reach the microservice until `cutoverNotification` is explicitly toggled.
4. **Mock Provider Email Sinkholing (HIGH / P1):**  
   Defaulting to `MockEmailProviderAdapter` in production profiles allows silent loss of transactional notifications if credentials are misconfigured.

---

## 6. Recommended Next Actions

1. Authorize Git tracking and milestone commit of the 100 microservice files (`FIX-01`).
2. Proceed to **Module 02: Database & Data Ownership Strategy** to decouple cross-service foreign keys and resolve the `CALENDAR_REMINDERS` constraint failure.
3. Review Document B (`notification-file-inventory.md`), Document C (`notification-audit-findings-register.md`), Document D (`notification-module-traceability-matrix.md`), and Document E (`notification-implementation-dependency-plan.md`).
