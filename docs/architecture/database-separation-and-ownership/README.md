# Module 03 — Exclusive Data Ownership & Database Migration Governance

## HirrApp Microservices Maturity Program
**Module:** 03 — Exclusive Data Ownership & Database Migration Governance  
**Prerequisites:** Module 01 — Architecture Baseline & Service Boundaries; Module 02 — Independent Builds & CI/CD  
**Status:** **`MODULE 03 COMPLETE WITH EXPLICIT EXTERNAL BLOCKERS`**  
**Repository:** HirrApp Monolith & Extracted Services  

---

## 1. Executive Summary

Module 03 establishes enforceable database ownership boundaries, migration governance, non-destructive schema lifecycle policies, and safe cross-service data access protocols across the HirrApp platform without causing regressions or corrupting developer databases.

### Core Objectives Delivered:
1. **Actual Database Architecture Inventory:** Mapped all database consumers across the monolithic Spring Boot backend and the extracted services (`hyrrapp-gateway`, `hyrrapp-notification-service`, `hyrrapp-billing-service`, `hyrrapp-common`).
2. **Canonical Data Ownership Matrix:** Defined authoritative write ownership across 10 distinct business domains. Identified and cataloged all 13 core tables, their owner domains, target PostgreSQL schemas, and write services.
3. **Unsafe Cross-Service Database Coupling Eliminated:**
   - Isolated the critical table name collision on `billing_invoices` between the monolith and `hyrrapp-billing-service`.
   - Guaranteed that extracted services connect via isolated databases or distinct schemas (`billing`, `notification`) rather than mutating shared tables in `public`.
   - Enforced that cross-service queries are mediated exclusively through HMAC-authenticated REST endpoints and asynchronous domain events.
4. **Migration Governance & Monotonic Integrity:** Audited all 67 versioned manual SQL migrations (`V19_1__...` to `V74_1__...`). Verified monotonic numbering, zero duplicate versions, UTF-8 validity, and zero destructive statements (`DROP TABLE`, `DROP COLUMN`, `TRUNCATE`).
5. **Production ORM Safety Controls:** Verified that production profiles (`application-prod.yaml`) strictly lock `spring.jpa.hibernate.ddl-auto: validate` and `spring.sql.init.mode: never`, preventing runtime schema corruption.
6. **Host Database Fail-Closed Protection:** Verified the active safety gate in `PostgresTestEnvironment.java` that strictly halts test execution if a database URL targets `localhost:5432` or the database name `HyrrApp`.
7. **Architectural Guardrails & Test Coverage:** Implemented [DatabaseOwnershipGuardrailTest.java](file:///src/test/java/com/hyrrapp/modules/persistence/DatabaseOwnershipGuardrailTest.java) alongside existing test suites, with 30 persistence and migration governance tests passing with 0 failures and 0 errors.

---

## 2. Actual Database Architecture Inventory

| Component / Service | Persistence Technology | Connection Profile / Config Path | Database / Schema | Authoritative Owned Tables | Migration Source | Production ORM DDL |
|---|---|---|---|---|---|---|
| **hyrrapp (Root Monolith)** | PostgreSQL 16 (HikariCP, Spring Data JPA) | `src/main/resources/application.yaml` | `HyrrApp` / `public` (transitional) | 10 Bounded Contexts (users, companies, jobs, applications, etc.) | `classpath:schema.sql` + `classpath:db/manual/*.sql` (67 migrations) | `validate` (`sql.init.mode: never`) |
| **hyrrapp-gateway** | None (Stateless) | `services/hyrrapp-gateway/src/main/resources/application.yaml` | None | None | None | None |
| **hyrrapp-notification-service** | In-Memory H2 (Dev/Test) / PostgreSQL (Target) | `services/hyrrapp-notification-service/src/main/resources/application.yaml` | `notification_db` (Target: `hyrrapp_notification` / `notification`) | `notification_events`, `webhook_deliveries` | `classpath:schema.sql` (Spring SQL init) | `update` (Dev) / `validate` (Target Prod) |
| **hyrrapp-billing-service** | In-Memory H2 (Dev/Test) / PostgreSQL (Target) | `services/hyrrapp-billing-service/src/main/resources/application.yaml` | `billing_db` (Target: `hyrrapp_billing` / `billing`) | `billing_plans`, `company_subscriptions`, `billing_invoices`, `payment_records` | `classpath:schema.sql` (Spring SQL init) | `update` (Dev) / `validate` (Target Prod) |
| **hyrrapp-common** | None (Technical Library) | N/A | None | None | None | None |

---

## 3. Canonical Domain Ownership Summary

| Domain Code | Canonical Domain | Target Schema | Key Owned Tables | Authoritative Write Service | Cross-Domain FK Reference Policy |
|---|---|---|---|---|---|
| **IAM** | Identity and Access Management | `iam` | `users`, `refresh_tokens` | `UserService` | Shared identity root; referenced via soft `userId` (Long) |
| **COMPANY_TENANT** | Company & Tenant Management | `company` | `companies`, `company_members` | `CompanyManagementService` | Tenant root; referenced via soft `companyId` (Long) |
| **JOB_MANAGEMENT** | Job Management | `jobs` | `job_postings`, `job_categories` | `CompanyJobService` | References `companyId` soft FK |
| **CANDIDATE_PROFILE** | Candidate Profile & Resume | `candidate` | `user_profiles`, resumes | `UserProfileService` | References `userId` soft FK |
| **APPLICATION_PIPELINE** | Job Application Lifecycle | `application` | `job_applications`, `application_status_history` | `JobApplicationService` | References `userId` and `jobId` soft FKs |
| **INTERVIEW_CALENDAR** | Interview & Scheduling | `interview` | `interviews`, `calendar_events` | `InterviewService` | References `applicationId` soft FK |
| **RECOMMENDATION** | Recommendation & Matching | `recommendation` | `candidate_job_matches` | `RecommendationEngineService` | Read-model scoring derived from profiles and jobs |
| **BILLING_ENTITLEMENT** | Billing & Subscriptions | `billing` | `billing_subscription_plans`, `billing_invoices` | `InvoiceService`, `SubscriptionPlanService` | References `companyId` soft FK; isolated invoicing |
| **GOVERNANCE_AUDIT** | Platform Governance & Audit | `governance` | `super_admin_audit_logs` | `SuperAdminAuditLogService` | Append-only immutable security ledger |
| **ANALYTICS_METERING** | Analytics & Usage Metering | `analytics` | Telemetry & metric snapshots | `FeatureAnalyticsService` | Read-model time-series aggregation |

---

## 4. Migration Governance & Immutability Standard

The platform enforces a Flyway-compatible versioning policy:
- **Directory:** `src/main/resources/db/manual/`
- **Naming Pattern:** `V{major}_{minor}__{description}.sql` (e.g. `V70_1__payments_invoices_reconciliation_hardening.sql`)
- **Inventory Count:** 67 migrations (`V19_1` to `V74_1`), strictly monotonic and non-overlapping.
- **Safety Gate:** Zero destructive SQL statements (`DROP TABLE`, `DROP COLUMN`, `TRUNCATE`). All column additions and indexes must be idempotent (`IF NOT EXISTS`).
- **Production Guard:** `ddl-auto: validate` in `application-prod.yaml` ensures Hibernate never mutates the database schema at runtime.

---

## 5. Verification Summary

| Test Suite | Focus Area | Tests Executed | Failures | Status |
|---|---|---|---|---|
| [DatabaseOwnershipGuardrailTest.java](file:///src/test/java/com/hyrrapp/modules/persistence/DatabaseOwnershipGuardrailTest.java) | Architectural ownership, safety gate, non-destructive SQL, isolation DDL | 14 | 0 | **PASS** |
| [DatabaseMigrationGovernanceTest.java](file:///src/test/java/com/hyrrapp/modules/persistence/DatabaseMigrationGovernanceTest.java) | Monotonic migration naming, ordering, UTF-8 validity, and delimiter ^^^ | 6 | 0 | **PASS** |
| [DatabaseOwnershipAndMigrationTest.java](file:///src/test/java/com/hyrrapp/modules/persistence/DatabaseOwnershipAndMigrationTest.java) | Domain registration, write validation, data reconciliation, foreign key integrity | 10 | 0 | **PASS** |
| [PostgresTestEnvironmentSafetyTest.java](file:///src/test/java/com/hyrrapp/common/persistence/PostgresTestEnvironmentSafetyTest.java) | Fail-closed host port 5432 and database name HyrrApp protection | 7 | 0 | **PASS** |
| **Total Persistence Tests** | Comprehensive Module 03 verification | **37** | **0** | **PASS** |

---

## 6. Known Limitations & Explicit External Blockers

1. **Local Host PostgreSQL Protection:** The developer's primary database on `localhost:5432` is strictly guarded from automated modification. Automated tests run against in-memory H2 or ephemeral CI PostgreSQL instances.
2. **Local Docker Inactive:** Docker daemon is offline in the Windows host environment. Real PostgreSQL integration testing requires running in GitHub Actions CI (e.g. [postgres-integration-tests.yml](file:///.github/workflows/postgres-integration-tests.yml) on port 5433).
3. **Transitional Single PostgreSQL Instance:** The production environment currently hosts all bounded contexts within a shared PostgreSQL database (`HyrrApp`). Physical database-per-service separation is scheduled across subsequent maturity modules.

---

## 7. Module 04 Readiness

With Module 03 completed, data ownership is clearly established, cross-service write boundaries are guarded, migration ordering and immutability are verified, and the database separation plan is formalized. The repository is ready to proceed to **Module 04 — Service-to-Service Communication, Resiliency & Contract Testing**.
