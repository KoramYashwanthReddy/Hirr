# HirrApp Staged Database Separation & Cutover Plan

## 1. Multi-Phase Database Transition Strategy

To minimize risk and avoid data loss, the transition from a shared monolithic database to exclusive database-per-service ownership is executed across three deliberate, verifiable phases:

```mermaid
graph LR
    Phase1["Phase 1: Shared Database, Public Schema"] --> Phase2["Phase 2: Multi-Schema Isolation (PostgreSQL Schemas)"]
    Phase2 --> Phase3["Phase 3: Physical Database-per-Service Instances"]
```

---

## 2. Phase Breakdown & Execution Mechanics

### Phase 1: Shared Database, Monolithic Schema (Current State)
- **Database:** Single PostgreSQL database (`HyrrApp`) on port `5432`.
- **Schema:** All tables reside in `public`.
- **Consumers:** Monolith reads and writes all core domain tables. Extracted microservices (`notification-service`, `billing-service`) run with isolated in-memory databases (`notification_db`, `billing_db`) in test/dev and mock configurations.
- **Controls Enforced:**
  - `DatabaseOwnershipRegistry` prevents internal services from modifying tables owned outside their bounded context.
  - Fail-closed test safety gate prevents automated tests from touching port `5432`.
  - All migrations are non-destructive and monotonically versioned.

---

### Phase 2: Schema-per-Service Isolation (Intermediate Safe Milestone)
- **Database:** Single PostgreSQL cluster / database.
- **Isolation Mechanism:** Dedicated PostgreSQL schemas (`CREATE SCHEMA IF NOT EXISTS <schema>;`):
  - `iam`: `users`, `refresh_tokens`, `user_credentials`
  - `company`: `companies`, `company_members`, `company_branding`
  - `jobs`: `job_postings`, `job_categories`, `job_templates`
  - `candidate`: `user_profiles`, `resumes`, `skills_catalogue`
  - `application`: `job_applications`, `cumulative_application_ledger`
  - `interview`: `interviews`, `calendar_events`
  - `recommendation`: `candidate_job_matches`
  - `billing`: `billing_subscription_plans`, `billing_invoices` (isolated from `public`)
  - `notification`: `notification_events`, `webhook_deliveries`
  - `governance`: `super_admin_audit_logs`, `security_events`
  - `analytics`: `feature_analytics_events`, `metric_snapshots`
- **Execution Script:** `SchemaIsolationStrategy.generateSchemaCreationDdl()` and `generateTableMoveDdl()`.
- **Table Move Execution:**
  ```sql
  ALTER TABLE IF EXISTS public.users SET SCHEMA iam;
  ALTER TABLE IF EXISTS public.companies SET SCHEMA company;
  ALTER TABLE IF EXISTS public.job_postings SET SCHEMA jobs;
  ALTER TABLE IF EXISTS public.billing_invoices SET SCHEMA billing;
  ```
- **Connection Configuration:** Each service or datasource configures its PostgreSQL `search_path`:
  ```
  jdbc:postgresql://localhost:5432/HyrrApp?currentSchema=billing
  ```
- **Benefit:** Logical isolation with zero physical network hop latency and instant rollback capability.

---

### Phase 3: Physical Database-per-Service (Target Architecture)
- **Databases:**
  1. `hyrrapp_core`: Core platform contexts (IAM, Company, Jobs, Applications, Profiles).
  2. `hyrrapp_billing`: Isolated billing database (plans, subscriptions, invoices, payment records).
  3. `hyrrapp_notification`: Isolated notification and webhook delivery database.
- **Database Credentials:** Dedicated database users with least-privilege grants:
  - `hyrrapp_billing_user` granted access ONLY to `hyrrapp_billing`.
  - `hyrrapp_notif_user` granted access ONLY to `hyrrapp_notification`.
- **Cross-Service Reads/Writes:** Physical database links (`dblink` or foreign data wrappers) are strictly prohibited. All cross-service coordination occurs via HMAC-authenticated REST calls and asynchronous domain events.

---

## 3. Data Migration & Cutover Sequence for Extracted Services

### Candidate 1: Notification & Webhook Delivery Service
- **Why First:** Notification data (`notification_events`, `webhook_deliveries`) is leaf-level and does not have foreign keys inbound from other business domains.
- **Cutover Sequence:**
  1. *Provision Database:* Spin up isolated PostgreSQL database `hyrrapp_notification`.
  2. *Schema Initialization:* Apply `services/hyrrapp-notification-service/src/main/resources/schema.sql`.
  3. *Dual-Route Dispatch:* Monolith event publishers dispatch notifications to both legacy table and notification microservice via REST endpoint `/internal/notification/send`.
  4. *Verify Delivery:* Confirm delivery metrics and receipt verification in `hyrrapp-notification-service`.
  5. *Decommission Legacy Path:* Switch notification routing exclusively to `hyrrapp-notification-service` through the gateway.

### Candidate 2: Billing & Subscriptions Service
- **Why Second:** High commercial criticality requires strict financial reconciliation before final cutover.
- **Cutover Sequence:**
  1. *Provision Database:* Spin up isolated PostgreSQL database `hyrrapp_billing`.
  2. *Schema Initialization:* Apply `services/hyrrapp-billing-service/src/main/resources/schema.sql`.
  3. *Reconcile Historical Plans:* Run `DataReconciliationService.reconcileTable("billing_plans", sourceCount, targetCount, orphanCount)` to guarantee 100% price and tier fidelity.
  4. *Synchronize Active Subscriptions:* Export active `company_subscriptions` and import with matching start/end period timestamps.
  5. *Route Verification:* Gateway routes `/api/v1/billing/**` to `hyrrapp-billing-service`. Monolith verifies enterprise entitlements via HMAC internal endpoint `/internal/billing/entitlements/{companyId}`.
  6. *Financial Reconciliation Verification:* Run nightly reconciliation jobs to assert zero payment or invoice discrepancies between the microservice and financial ledger.

---

## 4. Verification and Data Reconciliation Mechanisms

Data integrity during separation is enforced by `DataReconciliationService`:
1. **Row Count Parity:** Validates that source and target table record counts match exactly (`status: MATCHED`).
2. **Orphaned Record Detection:** Scans for records referencing non-existent tenant or foreign-key IDs (`status: ORPHANED_DATA`).
3. **Tenant Invariant Verification:** Verifies that tenant-scoped records (`company_id`) are never mixed across company boundaries during migration.
4. **Foreign Key Integrity:** Verifies referential consistency between parent entities (`job_applications`) and child records (`interviews`).
