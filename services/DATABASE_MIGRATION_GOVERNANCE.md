# HirrApp Microservices Database Migration Governance and Schema Ownership

## 1. Executive Summary & Policy

In the HirrApp microservices architecture, each domain microservice possesses **exclusive, authoritative single-writer ownership** over its database tables and schemas. Cross-domain data access through direct SQL queries or shared-table manipulation is strictly prohibited. All cross-service data queries and mutations must flow through explicit REST APIs or event contracts secured with internal service tokens and tenant correlation context.

---

## 2. Service Schema Ownership Matrix

| Service | Primary Port | Authoritative Tables Owned | Data Classification | Shared Tables Permitted |
| :--- | :--- | :--- | :--- | :--- |
| **`hyrrapp-notification-service`** | `8082` | `notification_events`, `webhook_deliveries` | Operational & Event Delivery Audit | **NONE** (Zero cross-domain writes) |
| **`hyrrapp-billing-service`** | `8083` | `billing_plans`, `company_subscriptions`, `billing_invoices`, `payment_records` | Financial Ledger & Entitlements | **NONE** (Zero cross-domain writes) |
| **`hyrrapp-identity-service`** | `8084` | `users`, `auth_refresh_tokens`, `external_identities`, `auth_otp_challenges`, `auth_audit_events` | Identity, Sessions & Auth Audit | Transitional mirror of monolith `users`, `auth_refresh_tokens`, `external_identities` during extraction |
| **`hyrrapp-profile-service`** | `8085` | `user_profiles`, `user_experiences`, `user_educations`, `user_skills`, `user_certifications`, `user_projects`, `user_job_preferences`, `profile_audit_events` | Candidate Profile & Preferences | **NONE** (Isolated service schema; monolith `user_profiles`/`user_job_preferences` retired into `users` JSONB) |
| **`hyrrapp-gateway`** | `8080` | *(Stateless reverse proxy)* | Edge Ingress Routing | **NONE** (No persistence layer) |
| **`hyrrapp-core-backend`** (Monolith Kernel) | `8081` | `users`, `companies`, `job_postings`, `job_applications`, `interviews` | Core Monolith Kernel | Transitional ownership awaiting extraction |

---

## 3. Migration and Baseline Strategy

### 3.1 Service-Owned DDL Baseline
Each extracted microservice defines its own DDL schema under `src/main/resources/db/schema.sql`:
- **`hyrrapp-notification-service/src/main/resources/db/schema.sql`**:
  - `notification_events`: Event UUID, tenant ID, recipient email, template code, status (`PENDING`, `SENT`, `FAILED`), retry counter, timestamps.
  - `webhook_deliveries`: Delivery UUID, target URL, payload, HTTP status code, delivered flag.
- **`hyrrapp-billing-service/src/main/resources/db/schema.sql`**:
  - `billing_plans`: Invariant tier codes (`FREE` â‚¹1, `PREMIUM` â‚¹5, `PRO` â‚¹15), billing cycles, quotas.
  - `company_subscriptions`: Company tenant ID, plan code, status (`ACTIVE`, `EXPIRED`, `CANCELLED`), period timestamps.
  - `billing_invoices`: Invoice number, company tenant ID, currency (`INR`), amounts, payment status.
  - `payment_records`: Transaction reference, payment provider (`RAZORPAY`, `STRIPE`), idempotency key unique index, gateway status.

The core application baseline is `src/main/resources/db/schema.sql`. Its manually applied, versioned SQL files live in `src/main/resources/db/manual/` and use `V<major>_<minor>__<lower_snake_case_description>.sql`. The notification service's separately versioned scripts live under `src/main/resources/db/migration/` and use `V<version>__<lower_snake_case_description>.sql`. Keep schema baselines separate from versioned scripts; a file's directory alone does not mean Spring applies it automatically.

The core application now uses Flyway as its authoritative runtime migration mechanism:
- Runtime migration location: `src/main/resources/db/migration/`
- Clean-install baseline: `V1__core_schema_baseline.sql`
- Existing non-empty schemas are baselined at version 1 by `baseline-on-migrate`
- New core migrations must be added only under `db/migration/`
- `db/manual/` scripts remain historical/operational references and are not automatically executed by Spring or Flyway

### Shared authentication tables during identity extraction

The monolith's `src/main/resources/db/migration/` is the single DDL source of truth for the shared `users`, `auth_refresh_tokens`, and `external_identities` tables. The identity service's `src/main/resources/db/schema.sql` is a clean-install compatibility baseline for its isolated database and must mirror the columns and constraints relevant to those shared contracts (including `users.credential_version`; ephemeral password-reset tokens live in Redis `hirr:auth:pwd_reset:*` rather than `auth_password_reset_tokens`); it must not introduce an independently diverging definition. Schema changes to these tables require a core Flyway migration first, followed by a compatible identity-service baseline update. This DDL ownership rule does not itself complete runtime single-writer extraction: both applications currently contain write paths, which must be cut over explicitly before claiming identity-service-only writes.

### Profile service schema ownership

`hyrrapp-profile-service/src/main/resources/db/schema.sql` is the single-writer DDL baseline for the extracted profile service's isolated database (`user_profiles`, `user_job_preferences`, `user_experiences`, `user_educations`, `user_skills`, `user_certifications`, `user_projects`, `profile_audit_events`). In the monolith kernel, the legacy `user_profiles` and `user_job_preferences` tables have been consolidated into `users.profile_data` and `users.preferences` JSONB (`V1_52` / `V1_53`) and must not be recreated or queried directly by `hyrrapp-profile-service`.

### Jobs schema ownership during extraction

The monolith Flyway migration `V1_54__consolidate_jobs_schema_and_optimize_indexes.sql` owns the transitional DDL for the monolith's `job_postings`, `job_requisitions`, and the Jobs-template JSONB columns on `companies`. Standalone company form and requisition templates have no job or requisition parent, so their immutable versions must remain available in the company JSONB snapshot before source tables can be retired. The isolated `hyrrapp-jobs-service` database uses its own `src/main/resources/db/schema.sql` clean-install baseline for its five mapped tables. Its `job_postings` columns shared with the monolith must use the same names, types, and meanings; schema changes begin with a reviewed core Flyway migration and a compatible service baseline change. `ddl-auto: validate` checks the service baseline at startup instead of silently changing it.

DDL parity does not establish runtime single-writer ownership. Both applications still contain job-posting mutation paths; a separately verified routing cutover must establish one writer per database and preserve company authorization. Form versions are now read and written through job and company JSONB snapshots. `job_applications.form_snapshot` preserves the submitted form version, and `application_screening_item_assessments.criterion_snapshot` preserves the evaluated criterion definition. New screening-assessment writes leave the legacy logical ID column null and carry the ID in the snapshot. The Jobs contract migration `V1_56__drop_consolidated_jobs_tables.sql` removes the two known legacy foreign keys (screening criterion items and application form versions), preserves their identifier and snapshot columns, and drops the twelve retired source tables without CASCADE. Unexpected dependencies fail the migration; old writers must be stopped and historical audit data preserved before deployment. The service's transactional `job_search_outbox_events` must remain in its database with the job mutation. Cross-service audit delivery to `app_audit_platform_events` requires an authenticated event or API contract; the service must not write the monolith's audit table through direct SQL. The legacy `job_audit_events` table remains service-owned until that delivery and historical read migration are complete.

### 3.2 Backward and Forward Compatibility
- **Expand-Contract Pattern**: When adding fields, column additions must default to nullable or have safe defaults before application code references them.
- **Idempotent Webhooks**: All payment and webhook records enforce unique constraints on `idempotency_key` preventing double-charging or duplicate message dispatch.
- **Zero Cross-Table Foreign Keys across Services**: Services do not define SQL foreign keys pointing to tables owned by other services (e.g., `company_subscriptions.company_id` is a logical foreign key enforced via internal REST validation against Core Backend, not a physical SQL constraint).

---

## 4. Local & Production Isolation Rules

1. **Host Port Protection**: The developer's local host PostgreSQL instance on `localhost:5432` (`hyrrapp`) must **NEVER** be bound or mutated by microservices test suites or containers.
2. **Container Orchestration**: The multi-service local environment (`docker-compose.microservices.yml`) binds the isolated container PostgreSQL instance to port **5433** (`hyrrapp_services`), maintaining strict isolation.
3. **CI/CD Isolated Testcontainers**: In CI pipelines, dynamic random ports and ephemeral disposable containers ensure zero interference with external or shared databases.

---

## 5. Rollback and Disaster Recovery Runbook

1. **Forward Fix Preference**: Microservices prefer forward migration scripts with additive non-breaking changes.
2. **Rollback Pre-requisites**:
   - Stop ingress traffic via Gateway route blacklisting or returning HTTP 503 Maintenance.
   - Revert application container to previous tag.
   - Execute forward-compensating DDL/DML scripts if necessary.

