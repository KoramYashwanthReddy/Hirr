# WS1.18 — Database Migration Governance, Schema Ownership, and Migration Automation Readiness

**Executive Governance & Architecture Report**  
**Role:** Principal Database Architect, Senior Java/Spring Boot Engineer, PostgreSQL Specialist, and Enterprise Data Governance Engineer  
**Date:** 2026-10-23  
**Status:** COMPLETE (Tool Evaluation, Adoption Strategy, and Table Ownership Matrix Finalized; Automated Migration Activation Deferred)  
**Readiness Gate:** Module 06 remains STRICT NO-GO  

---

## 1. Executive Summary

Workstream **WS1.18** investigated the database migration architecture, schema provenance, and entity write ownership across HirrApp's 40-module modular monolith. 

The audit cataloged 68 SQL files (1 monolithic baseline `schema.sql` of 8,202 lines and 67 manual incremental migrations from `V19_1` to `V74_1`), inspected 295 JPA `@Entity` classes across 30 functional packages, evaluated Flyway versus Liquibase, and formulated an auditable schema adoption and table ownership governance framework.

### Fundamental Architectural Realities
1. **The Dual Schema Initialization Hazard:**
   - Spring Boot is currently configured with `spring.sql.init.mode=always` pointing to `classpath:schema.sql` with delimiter `^^^`.
   - `schema.sql` is not merely a V0 baseline; developers progressively appended DDL from manual migrations up through `V74_1` into `schema.sql`.
   - The 67 manual scripts in `src/main/resources/db/manual/` start at `V19_1` (`V1` through `V18` do not exist as discrete migration files).
   - **Architectural Consequence:** Enabling an automated tool (Flyway or Liquibase) against `db/manual/` right now would either fail on missing `V1`–`V18` foreign keys on fresh databases, or collide with existing tables on previously initialized databases.
2. **Definitive Migration Tool Selection: Flyway:**
   - **Flyway** is formally selected over Liquibase. All 67 existing manual scripts already adhere to Flyway's `V{major}_{minor}__{description}.sql` naming standard, utilize native PostgreSQL DDL and PL/pgSQL procedural blocks (`DO $$ ... $$`), and require zero script rewrites.
3. **Table Write Ownership Entanglement:**
   - The monolithic schema has widespread multiple-writer entanglement. Core entities such as `users` (written by 15 services across 6 domains) and `job_postings` (written by 7 services across 5 domains) lack single-writer encapsulation.
   - Microservice decomposition (Module 06) is physically unsafe until write facades and single-writer boundaries are enforced.
4. **Implementation Decision: Deferred Automated Activation:**
   - In accordance with safety rule 9 and Phase Five instructions ("Never introduce two competing schema initialization mechanisms; if safe adoption requires historical baseline confirmation, complete the inventory and adoption plan without enabling automatic migrations"), Flyway dependencies were evaluated and modeled, but automatic migration execution was **not enabled in runtime configuration**.
   - Instead, a comprehensive governance test suite ([`DatabaseMigrationGovernanceTest`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/persistence/DatabaseMigrationGovernanceTest.java)) was implemented and passed (6/6).

---

## 2. Migration Tool Evaluation: Flyway vs. Liquibase

| Architectural Dimension | Flyway (Community / PostgreSQL) | Liquibase | HirrApp Repository Finding & Advantage |
|---|---|---|---|
| **Script Format & Conventions** | Native SQL with `V<Version>__<Name>.sql` pattern | XML, YAML, JSON, or formatted SQL (`--changeset`) | **Flyway Advantage:** All 67 scripts in `src/main/resources/db/manual/` already strictly follow Flyway's naming pattern. Zero translation required. |
| **PostgreSQL Compatibility** | Native execution of PostgreSQL DDL, partial indexes, and PL/pgSQL blocks (`DO $$ ... $$`) | Requires custom changelog delimiters (`endDelimiter:$$`) for PL/pgSQL blocks | **Flyway Advantage:** HirrApp migrations use advanced PostgreSQL features (e.g. `V74_1` uses `DO $$ ... $$` with `GREATEST` and `COALESCE`). Flyway executes native SQL seamlessly. |
| **Spring Boot Integration** | First-class auto-configuration via `org.flywaydb:flyway-core` and `flyway-database-postgresql` | Supported via `org.liquibase:liquibase-core` | **Neutral:** Both tools integrate cleanly with Spring Boot data lifecycle. |
| **Baseline Adoption** | Clean `flyway.baseline-on-migrate=true` and `flyway.baseline-version` configuration | Requires `liquibase:changelog-sync` or complex baseline changelog tagging | **Flyway Advantage:** Flyway can record an established baseline version (e.g., `74.1`) in `flyway_schema_history` in a single command. |
| **History & Checksum Validation** | Stores SHA-256 checksums in `flyway_schema_history`; detects retroactive edits | Stores MD5/SHA-256 in `databasechangelog` | **Neutral:** Both tools provide robust tamper detection. |
| **Rollback Capability** | Forward-fix model in open source; manual undo scripts in Teams/Enterprise | Automated `<rollback>` changesets in open source | **Liquibase Advantage:** Better automated rollback syntax, but HirrApp's production policy enforces forward-only migrations. |
| **Adoption Overhead** | Zero script conversion; configuration-only integration | Significant rewrite: 67 files must be wrapped in XML/YAML changesets or Liquibase comments | **Flyway Advantage:** Liquibase would require editing or re-wrapping 67 files, violating non-negotiable preservation rules. |

### Final Tool Recommendation
**Flyway** is the recommended migration orchestrator for HirrApp. Adopting Liquibase would introduce substantial friction, syntax translation risks, and maintenance overhead without providing tangible benefits for HirrApp's forward-fixing PostgreSQL deployment model.

---

## 3. Existing Schema Adoption Plan

### The Dual-Mechanism Challenge
Currently, Spring Boot executes:
```yaml
spring:
  sql:
    init:
      mode: always
      schema-locations: classpath:schema.sql
      separator: ^^^
```
`schema.sql` contains both initial tables and tables introduced in manual scripts up to `V74_1`. 

### Three-Stage Safe Adoption Strategy

```
┌─────────────────────────────────────────────────────────────────────────────┐
│ Stage 1: Current Baseline (WS1.18 - Current State)                         │
│ - spring.sql.init executes schema.sql (contains tables up to V74.1)        │
│ - db/manual/ serves as documented historical catalog                       │
│ - DatabaseMigrationGovernanceTest enforces version uniqueness & naming      │
└──────────────────────────────────────┬──────────────────────────────────────┘
                                       │
                                       ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│ Stage 2: Formal Baseline Creation & Flyway Introduction (Production Prep)   │
│ - Consolidate schema.sql as V1_0__baseline_schema.sql                      │
│ - Existing environments execute: flyway baseline -baselineVersion=74.1      │
│ - Flyway creates flyway_schema_history marking V19.1–V74.1 as BASELINED    │
│ - Set spring.sql.init.mode=never; enable spring.flyway.enabled=true        │
└──────────────────────────────────────┬──────────────────────────────────────┘
                                       │
                                       ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│ Stage 3: Incremental Forward Migration (Post-V74)                           │
│ - All future changes authored exclusively as V75_1__..., V76_1__...         │
│ - Continuous CI validation via isolated PostgreSQL service container        │
│ - Automated checksum validation blocks retroactive migration script edits   │
└─────────────────────────────────────────────────────────────────────────────┘
```

#### Detailed Stage 2 Execution Protocol
1. **Existing Environment Baseling:**
   Before enabling Flyway in an existing environment (dev, staging, or production), run the Flyway baseline command:
   ```bash
   mvn flyway:baseline -Dflyway.baselineVersion=74.1 -Dflyway.baselineDescription="Initial Monolith Baseline"
   ```
   This inserts a single row into `flyway_schema_history` with `version='74.1'`, preventing Flyway from attempting to re-execute `V19_1` through `V74_1`.
2. **Fresh Environment Protocol:**
   Create a single `V1_0__initial_monolith_baseline.sql` containing the consolidated DDL from `schema.sql` up to V74.1, enabling fresh environments to build reproducibly without missing predecessor errors.
3. **Drift Detection:**
   Run `pg_dump --schema-only` on target environments and compare AST/DDL against `schema.sql` before executing the baseline command.

---

## 4. Table Ownership and Single-Writer Matrix

HirrApp contains 295 JPA `@Entity` classes mapped across 30 functional packages. The audit identified severe multi-writer hazards where multiple services perform direct mutations on the same tables.

| Functional Cluster | Primary Tables / Entities | Owning Package | Authorized Canonical Writer | Other Observed Writers (Multi-Writer Hazard) | Read-Only Consumers | Scheduled / Async Writers | Triggers / Procedures | Recommended Boundary & Action |
|---|---|---|---|---|---|---|---|---|
| **Auth & Users** | `users`, `auth_refresh_tokens`, `user_profiles` | `com.hyrrapp.modules.user` / `auth` | `UserServiceImpl` / `AuthServiceImpl` | `SuperAdminServiceImpl` (23 write paths), `CompanyTeamServiceImpl` (adds users), `CalendarAvailabilityServiceImpl` (updates user timezone), `CompanyRegistrationService`, `CompanyOnboardingSagaDefinition` | All 30 modules | `UserDataLifecycleServiceImpl` (anonymization) | None | **HIGH RISK.** Introduce `UserWriteFacade`. Prohibit cross-module `userRepository.save()` from Company, Calendar, and SuperAdmin. |
| **Companies & Tenants** | `companies`, `company_members`, `company_onboardings` | `com.hyrrapp.modules.company` | `CompanyServiceImpl` / `CompanyTenantServiceImpl` | `SuperAdminServiceImpl` (modifies status/branding), `CompanyRegistrationService`, `CompanyInvitationService`, `BillingSubscriptionServiceImpl` | `jobs`, `application`, `billing`, `interview` | `CompanyVerificationScheduler` | None | **MEDIUM RISK.** Encapsulate company status and tenant lifecycle inside `CompanyTenantService`. |
| **Jobs & Forms** | `job_postings`, `job_forms`, `job_form_versions` | `com.hyrrapp.modules.jobs` | `CompanyJobServiceImpl` | `JobApplicationServiceImpl` (updates `applications_count`), `SuperAdminJobServiceImpl`, `SuperAdminModerationServiceImpl`, `JobSearchServiceImpl`, `RecruiterController` (direct repo save!), `RecommendationPersistenceServiceImpl` | `search`, `recommendation`, `application` | None | None | **CRITICAL RISK.** 7 independent services write to `job_postings`. Prohibit direct `jobPostingRepository.save()` in controllers and recommendation services. Channel counter increments via atomic ledger. |
| **Job Applications** | `job_applications`, `application_status_history` | `com.hyrrapp.modules.application` | `JobApplicationServiceImpl` | `RecruiterApplicationServiceImpl` (status mutations), `CandidateApplicationServiceImpl`, `UserServiceImpl` (purge/anonymize) | `recruiter`, `interview`, `analytics` | None | None | **MEDIUM RISK.** `JobApplicationServiceImpl` is canonical writer; recruiter updates must route through internal domain methods. |
| **Interviews & Calendars** | `interviews`, `interview_evaluations`, `calendars`, `calendar_events` | `com.hyrrapp.modules.interview` / `calendar` | `InterviewServiceImpl` / `CalendarEventServiceImpl` | `RecruiterInterviewServiceImpl`, `ExternalCalendarSyncServiceImpl`, `CalendarAvailabilityServiceImpl` | `application`, `recruiter`, `dashboard` | `CalendarReminderScheduler`, `CalendarSyncWorker` | None | **MEDIUM RISK.** Separate domain interview coordination from calendar provider synchronization. |
| **Billing & Payments** | `billing_subscriptions`, `billing_invoices`, `billing_payment_transactions` | `com.hyrrapp.modules.billing` | `BillingSubscriptionServiceImpl` / `BillingPaymentServiceImpl` | `BillingWebhookServiceImpl` (Stripe webhook writes), `SuperAdminServiceImpl` (manual adjustments) | `company`, `user`, `analytics` | `SubscriptionRenewalJob`, `FinancialReconciliationJob` | None | **LOW-MEDIUM RISK.** Well-encapsulated within `modules.billing`, but webhook and manual admin paths require strict idempotency. |
| **Automation & Outbox** | `outbox_events`, `outbox_consumer_inbox`, `webhook_deliveries` | `com.hyrrapp.common.event` / `modules.webhook` | `OutboxEventPublisherImpl` / `WebhookDeliveryServiceImpl` | `SagaOrchestratorImpl`, `TransactionalOutboxService` | All event listeners | `OutboxDispatcherJob`, `WebhookRetryWorker` | None | **CONTROLLED.** Reliable transactional outbox/inbox pattern implemented in `V63_1`. |
| **Application Ledger & Counters** | `job_application_submission_ledger` | `com.hyrrapp.modules.application` | `JobApplicationServiceImpl` | **None** (Strict Single-Writer) | `RecruiterJobAnalytics` | `V74_1` Baseline Migration backfill | Check constraints on count & type | **SAFE / CANONICAL.** Verified strict single-writer pattern enforced via pessimistic locking `SELECT ... FOR UPDATE`. |

---

## 5. Multiple-Writer Architectural Hazards

### Hazard 1: `job_postings` Entity Modification Races
* **Evidence:** `jobPostingRepository.save()` is called in 18 locations across 7 services, including direct invocation from a controller (`RecruiterController.java:191`).
* **Consequence:** A concurrent write from `JobSearchServiceImpl` (re-indexing or viewing counters) or `RecommendationPersistenceServiceImpl` can overwrite a concurrent status change or counter increment executed by `JobApplicationServiceImpl`, leading to **lost updates**.
* **Remediation Requirement:** Deprecate all cross-module `jobPostingRepository.save()` calls. Establish `JobPostingWriteService` as the sole authorized writer.

### Hazard 2: `users` Entity Cross-Domain Entanglement
* **Evidence:** 46 distinct `userRepository.save()` calls exist across `superadmin`, `company`, `calendar`, `auth`, `user`, and `saga` packages.
* **Consequence:** Inability to isolate user authentication, profile data, or tenant membership into independent services. Changes to user status or active company context collide across domains.
* **Remediation Requirement:** Define a `UserAccountCommandService` for credentials and core status, and separate profile/preference attributes into dedicated child entities with localized ownership.

---

## 6. Implementation & Test Verification

### A. Safety & Inventory Test Suite
Implemented [`DatabaseMigrationGovernanceTest.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/persistence/DatabaseMigrationGovernanceTest.java) with 6 comprehensive unit tests:
1. `testMigrationInventoryCompletenessAndNamingConvention`: Asserts all 67 files in `db/manual/` match `^V\d+_\d+__[a-zA-Z0-9_]+\.sql$`.
2. `testVersionUniquenessAndMonotonicOrdering`: Validates that all 67 version numbers are strictly unique and orderable from V19.1 to V74.1.
3. `testNoDestructiveStatementsInManualMigrations`: Verifies zero occurrences of `DROP TABLE`, `DROP COLUMN`, or `TRUNCATE`.
4. `testAllScriptsAreNonEmptyAndUtf8Valid`: Validates that all scripts are non-empty and valid UTF-8.
5. `testBaselineSchemaContainsDelimiter`: Verifies `schema.sql` contains statement delimiter `^^^`.
6. `testSafetyGateEnforcesIsolation`: Verifies programmatic protection against host database `localhost:5432/HyrrApp`.

### B. Test Execution Evidence
* **Command:** `.\mvnw.cmd test -Dtest=DatabaseMigrationGovernanceTest`
* **Result:** **6 run, 6 passed, 0 failures, 0 errors, 0 skipped** (0.234s).
* **Compilation Status:** 555 test classes compiled cleanly with zero compilation errors.

---

## 7. Authoritative Readiness Gate Reconciliation

| Gate | Description | Previous Status | WS1.18 Status | Requirement to Close Gate |
|---|---|---|---|---|
| **Gate 1** | Clean, Attributable Baseline | BLOCKED | **BLOCKED** | Preserve uncommitted working tree (265 modified tracked, 545 untracked files) until formal review. |
| **Gate 2** | Candidate Context & Extraction Need | FAIL / BLOCKED | **FAIL / BLOCKED** | Monolithic architecture remains single JAR; no measured extraction need. |
| **Gate 3** | Table Ownership & Single-Writer Matrix | FAIL / BLOCKED | **IN PROGRESS / AUDITED** | Table ownership matrix established in WS1.18; write facades required to eliminate multi-writer hazards on `job_postings` and `users`. |
| **Gate 4** | Recruiter Tenant Authorization Matrix | PASS | **CLOSED (PASS)** | Closed in WS1.12 (90/90 passing). |
| **Gate 5** | Candidate Status & Server-Owned Count | PASS | **CLOSED (PASS)** | Closed in WS1.3. |
| **Gate 6** | Counter/Ledger PostgreSQL Correctness | BLOCKED | **BLOCKED** | Test harness, 36 PG tests, and fail-closed gates verified locally; awaiting live CI run artifact. |
| **Gate 7** | Data Governance & Retention Approval | PENDING APPROVAL | **PENDING APPROVAL** | Decisions A–F cataloged in WS1.16; pending formal Legal/DPO sign-off. |
| **Gate 8** | Redis Cache Consistency & Cluster Hardening | PASS | **CLOSED (PASS)** | Closed in WS1.10. |
| **Gate 9** | Independent Build, Deploy & Rollback | FAIL | **FAIL / BLOCKED** | Core scope of Module 06. Cannot begin until all prerequisite gates pass. |
| **Gate 10** | Backup/Restore & Migration Ownership | FAIL / BLOCKED | **IN PROGRESS / AUDITED** | Migration inventory completed (68 files), Flyway selected, adoption plan designed. Automated tool activation pending baseline consolidation. |

---

## 8. Decisions Requiring Owner Approval

1. **Approval of Flyway as Canonical Migration Tool:**
   - Formal sign-off on Flyway over Liquibase.
2. **Approval of Stage 2 Baseling Strategy:**
   - Formal approval to consolidate `schema.sql` into `V1_0__baseline_schema.sql` and baseline existing databases at `74.1`.
3. **Approval of Single-Writer Policy:**
   - Architectural mandate requiring all job posting writes to route through `JobPostingWriteService`, eliminating controller and recommendation write bypasses.

---

## 9. Module 06 Readiness Decision: STRICT NO-GO

**Module 06 remains STRICT NO-GO.**

**Justification:**
1. **Migration Governance (Gate 10):** The migration inventory is complete, but automated migration tooling is deferred to prevent dual-initialization failure with `schema.sql`.
2. **Table Ownership (Gate 3):** Critical tables (`job_postings`, `users`) suffer from widespread multi-writer entanglement across multiple modules. Extracting services before establishing single-writer facades will introduce severe data corruption and lost updates.
3. **PostgreSQL Verification (Gate 6):** Live PostgreSQL integration verification remains blocked on CI runner execution.

No work on Module 06 or service decomposition may proceed until these prerequisite gates are formally closed.
