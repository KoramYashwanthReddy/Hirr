# Notification-Side Subscription-Derived Eligibility Projection

## 1. Domain Boundary & Anti-Corruption Principles

The Notification & Email Microservice requires low-latency, zero-hop subscription entitlement evaluations when deciding whether to dispatch high-volume notifications, queue webhooks, or enforce rate limits. However, the notification domain must **never**:
1. Own billing entities, payment methods, or card tokens.
2. Read directly from the billing database or share database schemas.
3. Establish a second authoritative billing system.

To satisfy these constraints, Module 29 introduces a **Local Subscription-Derived Eligibility Projection** (`CompanySubscriptionProjection`), maintaining only the minimum bounded context required for notification entitlement decisions.

---

## 2. Projection Entity Schema

The projection table is declared in PostgreSQL on port 5432:

```sql
CREATE TABLE IF NOT EXISTS notification_subscription_projections (
    id BIGSERIAL PRIMARY KEY,
    subscription_id BIGINT,
    company_id BIGINT NOT NULL UNIQUE,
    plan_code VARCHAR(64) NOT NULL,
    plan_version INT DEFAULT 1,
    status VARCHAR(32) NOT NULL,
    subscription_active BOOLEAN NOT NULL DEFAULT true,
    current_period_start TIMESTAMP WITHOUT TIME ZONE,
    current_period_end TIMESTAMP WITHOUT TIME ZONE,
    cancel_effective_at TIMESTAMP WITHOUT TIME ZONE,
    entitled_features TEXT,
    last_applied_event_id VARCHAR(255),
    last_applied_event_timestamp TIMESTAMP WITHOUT TIME ZONE,
    last_applied_version BIGINT NOT NULL DEFAULT 1,
    last_reconciled_at TIMESTAMP WITHOUT TIME ZONE,
    reconciliation_status VARCHAR(32) NOT NULL DEFAULT 'IN_SYNC',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_notif_sub_proj_company UNIQUE (company_id)
);

CREATE INDEX IF NOT EXISTS idx_notif_sub_proj_status ON notification_subscription_projections (status);
CREATE INDEX IF NOT EXISTS idx_notif_sub_proj_reconciled ON notification_subscription_projections (last_reconciled_at);
```

### 2.1 Field Taxonomy & Data Ownership

| Field | Purpose | Source of Truth |
| :--- | :--- | :--- |
| `company_id` | Tenant isolation key | Billing Domain Event / Envelope |
| `subscription_id` | Cross-reference identifier | Billing Domain |
| `plan_code` | Active tier (`ENTERPRISE`, `PROFESSIONAL`, `STANDARD`) | Billing Domain |
| `plan_version` | Billing plan schema version | Billing Domain |
| `status` | State machine status (`ACTIVE`, `CANCELLED`, `EXPIRED`) | Billing Domain |
| `subscription_active` | Fast boolean gate for entitlement enforcer | Computed in Notification Service |
| `entitled_features` | Comma-delimited list of granted feature IDs | Computed from `NotificationFeatureCatalog` |
| `last_applied_version` | Monotonic aggregate version fence | Billing Event / Aggregate Version |
| `reconciliationStatus` | Consistency health marker (`IN_SYNC`, `RECONCILED`, `BILLING_UNREACHABLE`) | Reconciliation Service |

---

## 3. Plan-to-Feature Mapping Engine

The notification service evaluates plan codes against the `NotificationFeatureCatalog` defined in Module 27:

```mermaid
graph TD
    Plan[Plan Code] -->|ENTERPRISE| F1[Outbound Webhooks]
    Plan -->|ENTERPRISE| F2[SMS Reminders]
    Plan -->|ENTERPRISE / PROFESSIONAL| F3[Billing Alerts]
    Plan -->|ENTERPRISE / PROFESSIONAL| F4[Custom Digest]
    Plan -->|STANDARD| F3
```

- **ENTERPRISE**: Unlocks all notification capabilities including outbound HTTP webhooks, cellular SMS notifications, automated digests, and high-volume billing alerts.
- **PROFESSIONAL**: Unlocks custom daily/weekly email digests and standard billing alerts.
- **STANDARD / GROWTH**: Restricted to standard billing alerts and system email notices.

---

## 4. Integration with Notification Entitlement Enforcer

Module 28's `DefaultSubscriptionEntitlementClient` checks the projection repository before falling back to defaults:

1. `DefaultSubscriptionEntitlementClient.resolveCompanyEntitlements(companyId)` looks up `projectionRepository.findByCompanyId(companyId)`.
2. If found, it converts the projection into `CompanyEntitlementDto`:
   - `subscriptionActive` $\leftarrow$ `projection.isSubscriptionActive()`.
   - `entitledFeatures` $\leftarrow$ `projection.getEntitledFeatures().split(",")`.
   - Quotas are assigned according to the tier.
3. If absent, it queries the authoritative billing service or falls back safely according to `fail-closed` configuration.

