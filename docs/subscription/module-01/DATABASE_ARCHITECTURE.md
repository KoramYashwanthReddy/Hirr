# HirrApp Subscription Platform — Database Architecture & Reconciliation

**Document Version:** 1.0.0  
**Module:** Module 01 — Subscription Platform Architecture & Existing-System Reconciliation  
**Database Engine:** PostgreSQL 15+ (Production) / H2 (In-memory testing)  
**Schema Location:** `src/main/resources/schema.sql` (Lines 986–1230)  

---

## 1. Database Architecture Overview

The HirrApp subscription and billing schema consists of **10 core tables** initialized in `schema.sql`. The persistence tier uses Spring Data JPA with Hibernate ORM.

### Current Database Table Inventory

| Table Name | Primary Key | Natural Key / Unique Constraint | Monetary Type | Record Count | Migration Status |
|---|---|---|---|---|---|
| `billing_subscription_plans` | `id BIGSERIAL` | `code VARCHAR(100) UNIQUE` | `NUMERIC(12,2)` | Active | Baseline in `schema.sql` |
| `billing_addon_products` | `id BIGSERIAL` | `code VARCHAR(100) UNIQUE` | `NUMERIC(12,2)` | Active | Baseline in `schema.sql` |
| `billing_subscriptions` | `id BIGSERIAL` | None (Scalar IDs) | `NUMERIC(12,2)` | Active | Baseline in `schema.sql` |
| `billing_payment_transactions` | `id BIGSERIAL` | `transaction_no UNIQUE` | `NUMERIC(12,2)` | Active | Baseline in `schema.sql` |
| `billing_invoices` | `id BIGSERIAL` | `invoice_number UNIQUE` | `NUMERIC(12,2)` | Active | Baseline in `schema.sql` |
| `billing_refunds` | `id BIGSERIAL` | `refund_no UNIQUE` | `NUMERIC(12,2)` | Active | Baseline in `schema.sql` |
| `billing_settings` | `id BIGSERIAL` | `setting_key UNIQUE` | N/A | Active | Baseline in `schema.sql` |
| `billing_audit_logs` | `id BIGSERIAL` | None | N/A | Active | Baseline in `schema.sql` |
| `billing_addon_purchases` | `id BIGSERIAL` | None | `NUMERIC(12,2)` | Active | Baseline in `schema.sql` |
| `billing_credit_ledger` | `id BIGSERIAL` | None | N/A | Active | Baseline in `schema.sql` |

---

## 2. Table-by-Table Evaluation & Reconciliation

### 1. `billing_subscription_plans`
* **Schema Definition:** `id`, `name`, `code`, `description`, `audience`, `billing_interval`, `price`, `currency`, `trial_period_days`, `features_json`, `feature_limits_json`, `status`, `display_order`, `effective_date`, `created_at`, `updated_at`, `created_by`, `updated_by`.
* **Evaluation:** Well-designed core catalog table. Currency defaults to `'INR'`. Unique index `idx_plan_code` protects against duplicate codes.
* **Integrity Gap:** Deleting a plan referenced by existing subscriptions causes foreign key orphaned reference issues at application level. Plan versioning is not yet present (scheduled for Module 03).
* **Module 01 Action:** Reused as-is. Enforced duplicate code rejection in application tier.

### 2. `billing_subscriptions`
* **Schema Definition:** `id`, `company_id`, `user_id`, `plan_id`, `subscriber_type`, `status`, `billing_interval`, `current_price`, `currency`, `start_date`, `renewal_date`, `trial_expiration_date`, `next_billing_date`, `payment_status`, `auto_renew`, `canceled_at`, `grace_period_ends_at`, `retry_count`, `last_renewal_attempt`, `created_at`, `updated_at`.
* **Evaluation:** Complete lifecycle attributes covering trials, grace periods, dunning retry counts, and cycle dates.
* **Integrity Gap:** Uses scalar `company_id` and `user_id` without database foreign keys; allows multiple `ACTIVE` rows for the same tenant.
* **Module 01 Action:** Reused as-is. Application-level check prevents duplicate active rows. Partial unique index migration scheduled for Module 07.

### 3. `billing_payment_transactions`
* **Schema Definition:** `id`, `transaction_no`, `customer_id`, `customer_type`, `plan_id`, `addon_product_id`, `amount`, `currency`, `provider_type`, `provider_order_id`, `provider_payment_id`, `provider_signature`, `status`, `failure_reason`, `raw_response_json`, `created_at`, `updated_at`.
* **Evaluation:** Indexes exist for `provider_order_id`, `provider_payment_id`, and `status`. Exact `NUMERIC(12,2)` monetary amount.
* **Integrity Gap:** Provider order ID and provider payment ID are indexed, but not marked UNIQUE at database level.
* **Module 01 Action:** Reused as-is. Unique provider constraint planned for Module 05.

### 4. `billing_invoices`
* **Schema Definition:** `id`, `invoice_number`, `subscription_id`, `transaction_id`, `customer_id`, `customer_type`, `billing_name`, `billing_email`, `billing_address`, `subtotal`, `tax_rate`, `tax_amount`, `total_amount`, `currency`, `status`, `due_date`, `paid_at`, `line_items_json`, `pdf_url`, `created_at`, `updated_at`.
* **Evaluation:** Snapshots financial calculation fields accurately (subtotal, tax rate, tax amount, total). Unique constraint on `invoice_number`.
* **Integrity Gap:** Line items stored as JSON rather than dedicated relational table. In-memory sequence used for numbering.
* **Module 01 Action:** Reused as-is. Normalized line item table and PDF generation scheduled for Module 08.

### 5. `billing_refunds`
* **Schema Definition:** `id`, `refund_no`, `transaction_id`, `customer_id`, `customer_type`, `amount`, `currency`, `reason`, `internal_notes`, `provider_refund_id`, `status`, `policy_applied`, `processed_by`, `created_at`, `updated_at`.
* **Evaluation:** Complete tracking of refund amount, policy applied, and administrative actor.
* **Integrity Gap:** Missing unique idempotency key; race condition possible on duplicate concurrent clicks.
* **Module 01 Action:** Reused as-is. Concurrency locking and provider API integration scheduled for Module 09.

### 6. `billing_addon_products`, `billing_addon_purchases`, `billing_credit_ledger`
* **Schema Definition:** Full add-on catalog, purchased balance, and immutable consumption ledger.
* **Evaluation:** Reusable double-entry ledger architecture.
* **Module 01 Action:** Reused as-is. Atomic debit enforced in Module 01 `EntitlementService`.

### 7. `billing_settings`
* **Schema Definition:** `id`, `setting_key UNIQUE`, `setting_value`, `category`, `is_secret`, `created_at`, `updated_at`.
* **Evaluation:** Stores provider keys and secrets.
* **Module 01 Action:** Reused as-is. Sensitive values masked in responses.

### 8. `billing_audit_logs`
* **Schema Definition:** `id`, `action`, `target_entity`, `target_id`, `actor_email`, `actor_role`, `outcome`, `severity`, `summary`, `metadata_json`, `created_at`.
* **Evaluation:** Indexed by `created_at DESC` and `action`.
* **Module 01 Action:** Reused as-is.

---

## 3. Evaluated Future Table Additions (Roadmap Scope)

The following tables were evaluated during reconciliation and are deliberately deferred to their appropriate roadmap modules:

| Proposed Table | Responsibility | Justification for Deferral | Target Module |
|---|---|---|---|
| `billing_plan_versions` | Immutable plan version history | Existing subscriptions preserve price snapshot; versioning needed when price modification API is built | Module 03 |
| `billing_webhook_events` | Durable webhook ingestion and deduplication | Webhook fail-closed validation contained in M01; durable event sourcing belongs to dedicated ingestion module | Module 06 |
| `billing_invoice_items` | Normalized relational invoice line items | `line_items_json` currently sufficient for baseline UI display | Module 08 |
| `billing_discounts` / `coupons` | Promotional vouchers and percentage discounts | Coupon engine belongs to catalog expansion | Module 15 |
| `billing_tax_rules` | Multi-state Indian GST and international VAT rates | Static 18% GST setting currently operational | Module 16 |

---

## 4. Module 01 Migration Statement

**No schema modifications or database migrations are required for Module 01.**

All 10 required tables already exist in `src/main/resources/schema.sql` with accurate monetary types (`NUMERIC(12,2)`), indexes, and primary keys. Executing non-essential DDL in Module 01 would violate the principle of non-destructive change and risk regression of existing test suites. Schema evolutions (such as adding foreign keys or partial unique indexes) will be implemented as modular, non-destructive migration scripts in their respective targeted functional modules (Modules 02–10).
