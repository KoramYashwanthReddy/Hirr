# Module 46 — Notification Data Portability, Schema Evolution & Migration Coordination: Baseline Audit

## 1. Overview and Architectural Scope

HirrApp's Notification & Email Microservice (`hyrrapp-notification-service`) manages a rich data domain spanning user notifications, delivery attempts, email template studio assets, recipient suppressions, digest aggregations, automation rules, operational feature flags, and tenant-specific configurations.

As the platform matures toward independently deployable microservices and strict tenant isolation, two architectural imperatives emerge:
1. **Notification Data Portability:** Supporting GDPR data subject access/portability requests for individual candidates/users and organization-level portability (export and rehydration) for hiring companies without leaking credentials, operational leases, or cross-tenant data.
2. **Backward-Compatible Schema Evolution:** Ensuring database migrations follow zero-downtime expand-and-contract patterns so that rolling deployments of application instances, background workers, and external consumers never experience schema-induced outages.

---

## 2. Complete Inventory of Notification Data and Ownership

| Entity / Table | Owning Service | Tenant Scope | Sensitivity | Portability Classification | Integrity Constraints |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `notifications` | Notification Service | `tenant_id` | PII (titles, messages) | **User-Portable** (for user), **Restricted** (for tenant) | PK `id`, `user_id`, indexed on `tenant_id`, `created_at` |
| `notification_preferences` | Notification Service | Global / Tenant | User preferences | **User-Portable** | PK `id`, unique on `user_id` |
| `notification_push_subscriptions` | Notification Service | `tenant_id` | Device endpoints | **User-Portable** (metadata) | PK `id`, unique on `endpoint` |
| `notification_feedbacks` | Notification Service | `tenant_id` | User sentiment | **User-Portable** | PK `id`, indexed on `notification_id` |
| `notification_tenant_configurations` | Notification Service | `tenant_id` | Company branding | **Tenant-Portable** | PK `id`, unique on `tenant_id`, `@Version revision` |
| `notification_automation_rules` | Notification Service | `tenant_id` | Workflow logic | **Tenant-Portable** | PK `id`, indexed on `tenant_id`, `status` |
| `notification_policies` | Notification Service | Global / Tenant | Governance rules | **Tenant-Portable** (Tenant-scoped only) | PK `id`, unique on `policy_key` |
| `email_studio_templates` | Notification Service | Global / Tenant | HTML/text templates | **Tenant-Portable** (Tenant-scoped only) | PK `id`, unique on `template_id` |
| `notification_delivery_records` | Notification Service | `tenant_id` | Provider attempts | **Operational** (Non-portable) | PK `id`, unique on `idempotency_key` |
| `email_delivery_webhook_events` | Notification Service | `tenant_id` | Raw webhook payloads| **Operational** (Non-portable) | PK `id`, unique on `event_id` |
| `scheduled_jobs` | Notification Service | `tenant_id` | Worker leases | **Operational** (Non-portable) | PK `id`, indexed on `status`, `next_run_at` |
| `notification_consumer_inbox` | Notification Service | Global | Broker dedup tokens | **Operational** (Non-portable) | PK `id`, unique on `message_id` |
| `notification_digest_batches` | Notification Service | `tenant_id` | Temporary batches | **Operational** (Non-portable) | PK `id`, indexed on `status` |
| `notification_usage_records` | Notification Service | `tenant_id` | Rate-limit counters | **Operational** (Non-portable) | PK `id`, unique on `(tenant_id, feature, period)` |
| `email_recipient_suppressions` | Notification Service | Global / Tenant | Bounce/Spam lists | **Restricted** (Non-exportable) | PK `id`, unique on `email` |
| `notification_feature_flags` | Notification Service | Global | Platform controls | **Restricted** (Non-exportable) | PK `id`, unique on `flag_key` |
| `notification_tenant_configuration_audits` | Notification Service | `tenant_id` | Immutable audits | **Restricted** (SuperAdmin only) | PK `id`, indexed on `tenant_id`, `timestamp` |

---

## 3. Migration Tooling and History

The notification service maintains versioned Flyway migrations under `services/hyrrapp-notification-service/src/main/resources/db/migration/`:
* `V1` — Baseline notification schema
* `V2` — Data integrity and retention indexes
* `V3` — Policy engine tables
* `V4` — Email template studio tables
* `V5` — Email delivery providers and DNS verifications
* `V6` — Suppression list and delivery events
* `V7` — Inbox preferences, quiet hours, and digests
* `V8` — Background jobs and execution tracking
* `V9` — Real-time SSE and browser push subscriptions
* `V10` — Explainability and feedback quality
* `V11` — Notification automation engine and rules
* `V12` — Tenant-specific notification configuration and audits (Module 45)

All tables and indexes are concurrently declared in `src/main/resources/schema.sql` with `CREATE TABLE IF NOT EXISTS` for seamless application initialization across both H2 testing and PostgreSQL staging/production environments.

---

## 4. Identified Gaps Prior to Module 46

1. **No Standardized Export Schema:** Data was retrieved only via fragmented CRUD APIs; no formal, versioned package existed to export user data (GDPR Art. 20) or tenant branding/workflows.
2. **Missing Rehydration / Import Verification:** Tenants migrating between environments had no safe import mechanism that validated schema versions, checked SHA-256 integrity, prevented cross-tenant injection, and reconciled setting conflicts.
3. **Absence of Migration Checkpointing:** Migrations ran without recording programmatic post-migration data integrity verifications (orphan record checks, constraint validation).
4. **Secret Leakage Risks:** Ad-hoc exports risked serializing provider credentials, internal worker locks, or other tenants' data.

