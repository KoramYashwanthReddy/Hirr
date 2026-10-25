# Module 48 — Architecture and Repository Audit

**Project:** HirrApp Enterprise Job Management & Recruitment Platform  
**Module:** 48 — Service Data Isolation, Event Consistency & Migration Recovery  
**Target Environment:** Java 21, Spring Boot 3.x, Spring Data JPA / Hibernate, PostgreSQL, Kafka, Redis  
**Audit Date:** October 2026  

---

## 1. Executive Baseline & Architectural Scope

HirrApp is transitioning from a modular monolith kernel into independently deployable microservices. The objective of **Module 48** is to audit, implement, enforce, and verify:
1. **Service Data Isolation & Single-Writer Boundaries**: Enforcing that every table is exclusively owned by a canonical domain service with unauthorized direct cross-domain writes strictly blocked.
2. **Database Migration Governance & Expand-and-Contract Lifecycle**: Guaranteeing non-breaking additive schema changes, resumable data migrations with durable checkpoints (`lastProcessedId`), and safe rollback protocols.
3. **Transactional Outbox & Event Consistency**: Guaranteeing atomic local database persistence uniting business mutations and domain events, reliable broker relay with exponential backoff and dead-letter isolation, and consumer inbox idempotency with monotonic aggregate sequence ordering.
4. **Cross-Service Workflow Consistency**: Verifying workflows across Jobs, Applications, Billing, Documents, and External Integrations without stale projections overwriting authoritative state.
5. **Independent-Deployment Readiness**: Formally evaluating build, runtime, configuration, and data independence for extracted services and transitional monolith components.

---

## 2. Codebase Baseline & Structural Inventory

### 2.1 Repository Structure
The HirrApp codebase consists of two complementary layers:
- **`hyrrapp-core-backend` (Modular Monolith Kernel)**:
  - Entry point: `com.hyrrapp.CareerTrackApplication`
  - Modules: `auth`, `user`, `company`, `jobs`, `application`, `interview`, `recommendation`, `billing`, `automation`, `integration`, `persistence`, `superadmin`.
  - Persistence Layer: Spring Data JPA repositories communicating with PostgreSQL schemas (`public`, `iam`, `company`, `jobs`, `candidate`, `application`, `interview`, `recommendation`, `billing`, `governance`).
- **`services/` (Extracted Microservices & Technical Libraries)**:
  - `hyrrapp-common`: Shared technical cross-cutting abstractions (zero entities, zero repositories).
  - `hyrrapp-gateway`: Edge ingress reverse proxy on port 8080 (stateless, zero persistence).
  - `hyrrapp-notification-service`: Notification and webhook dispatch on port 8082.
  - `hyrrapp-billing-service`: Standalone billing, subscriptions, invoices, and payment records on port 8083.
  - Additional domain services in transitional extraction (`hyrrapp-applications-service`, `hyrrapp-company-service`, `hyrrapp-governance-service`, `hyrrapp-identity-service`, `hyrrapp-interview-service`, `hyrrapp-jobs-service`, etc.).

### 2.2 Datasource Configuration & Scanning Boundaries
- In production, multi-tenant and per-service database connection settings are externalized:
  - `HIRR_NOTIFICATION_DB_URL`, `HIRR_BILLING_DB_URL`, etc.
  - HikariCP bounded connection pools with graceful shutdown hooks (`timeout-per-shutdown-phase`).
- In test environments, tests strictly run against an isolated in-memory H2 database in PostgreSQL mode (`jdbc:h2:mem:hyrrapp_test`), preventing any connection to developer or production databases.
- **Port 5432 Protection**: The `PostgresTestEnvironment.isUnsafeHostDatabase()` safety gate actively rejects any connection to host port 5432 or database names matching `hyrrapp` on any host.

---

## 3. Discovered Architectural Violations & Risk Classification

During the comprehensive audit, the following findings and risk categories were analyzed and addressed:

| Risk Level | Finding Description | Affected Component | Remediation Status |
| :--- | :--- | :--- | :--- |
| **CRITICAL** | **Unregistered Table Descriptors**: Tables created in Modules 42–47 (`user_documents`, `company_documents`, `verification_documents`, `job_form_definitions`, `workspace_entitlements`, etc.) lacked explicit ownership descriptors in `DatabaseOwnershipRegistry`. | `DatabaseOwnershipRegistry` | **REMEDIATED**: Added 12 authoritative table descriptors mapping all extended tables to canonical domains. |
| **CRITICAL** | **Missing Durable Migration Ledger**: Database migrations relied on script execution history without durable batch-level checkpointing (`lastProcessedId`) or automated crash recovery. | `com.hyrrapp.modules.persistence.migration` | **REMEDIATED**: Implemented `MigrationLedgerEntity`, `MigrationLedgerRepository`, and `MigrationRecoveryEngine`. |
| **HIGH** | **Cross-Domain Write Vulnerabilities**: Monolith services previously could directly inject JPA repositories of other domains without boundary checking. | Domain Services | **REMEDIATED**: `DatabaseOwnershipRegistry.validateWriteOwnership()` enforces boundary checks, throwing `UnauthorizedException`. |
| **HIGH** | **Expand-and-Contract Violation Risk**: Risk of premature destructive DDL changes (dropping columns or tables before consumers migrate). | Schema Migrations | **REMEDIATED**: Implemented strict phase validation (`EXPAND` -> `MIGRATE` -> `SWITCH` -> `CONTRACT`) with reconciliation gates. |
| **MEDIUM** | **Outbox Poison Event Accumulation**: Retries on unmapped topics or schema validation errors previously could block the outbox queue. | `ReliableOutboxEventPublisher` | **VERIFIED**: Non-transient errors route immediately to `DEAD_LETTER` with operator replay capabilities. |
| **MEDIUM** | **Out-of-Order Event Consumption**: Concurrent Kafka consumer threads could process aggregate updates out of monotonic version order. | `DefaultConsumerInboxService` | **VERIFIED**: `AggregateOrderingGuard` suppresses stale duplicate events and detects sequence gaps. |

---

## 4. Architectural Evidence & File References

- **Table Ownership Registry**: [`DatabaseOwnershipRegistry.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/persistence/ownership/DatabaseOwnershipRegistry.java)
- **Migration Recovery Engine**: [`MigrationRecoveryEngine.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/persistence/migration/MigrationRecoveryEngine.java)
- **Migration Ledger Entity**: [`MigrationLedgerEntity.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/persistence/migration/entity/MigrationLedgerEntity.java)
- **SuperAdmin Migration Controller**: [`SuperAdminMigrationRecoveryController.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminMigrationRecoveryController.java)
- **Transactional Outbox Service**: [`TransactionalOutboxService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/service/TransactionalOutboxService.java)
- **Consumer Inbox Service**: [`DefaultConsumerInboxService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/inbox/DefaultConsumerInboxService.java)
- **Aggregate Ordering Guard**: [`AggregateOrderingGuard.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/inbox/AggregateOrderingGuard.java)
- **Database Safety Guardrail Tests**: [`DatabaseOwnershipGuardrailTest.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/persistence/DatabaseOwnershipGuardrailTest.java)
- **Module 48 Verification Suite**: [`Module48ServiceDataIsolationAndMigrationRecoveryTest.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/persistence/Module48ServiceDataIsolationAndMigrationRecoveryTest.java)
