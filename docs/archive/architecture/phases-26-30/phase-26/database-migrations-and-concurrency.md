# Module 26 — Database Migrations and Concurrency

## 1. Relational Schema & Indices
The database schema for `hyrrapp-billing-service` is defined in `services/hyrrapp-billing-service/src/main/resources/schema.sql`.

```sql
CREATE TABLE IF NOT EXISTS company_subscriptions (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    plan_code VARCHAR(32) NOT NULL,
    plan_version INT NOT NULL DEFAULT 1,
    status VARCHAR(50) NOT NULL,
    current_period_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    current_period_end TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    trial_start TIMESTAMP WITHOUT TIME ZONE,
    trial_end TIMESTAMP WITHOUT TIME ZONE,
    cancel_requested_at TIMESTAMP WITHOUT TIME ZONE,
    cancel_effective_at TIMESTAMP WITHOUT TIME ZONE,
    cancellation_reason VARCHAR(512),
    billing_provider VARCHAR(64) DEFAULT 'MOCK',
    provider_customer_id VARCHAR(128),
    provider_subscription_id VARCHAR(128),
    auto_renew BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_subscription_company ON company_subscriptions(company_id);
CREATE INDEX IF NOT EXISTS idx_subscription_status ON company_subscriptions(status);
CREATE INDEX IF NOT EXISTS idx_subscription_period_end ON company_subscriptions(current_period_end);
CREATE INDEX IF NOT EXISTS idx_subscription_provider ON company_subscriptions(billing_provider, provider_subscription_id);

CREATE TABLE IF NOT EXISTS subscription_lifecycle_history (
    id BIGSERIAL PRIMARY KEY,
    subscription_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    previous_status VARCHAR(50),
    new_status VARCHAR(50) NOT NULL,
    transition_reason VARCHAR(512),
    actor_id VARCHAR(128),
    correlation_id VARCHAR(128),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sub_history_sub ON subscription_lifecycle_history(subscription_id);
CREATE INDEX IF NOT EXISTS idx_sub_history_company ON subscription_lifecycle_history(company_id);

CREATE TABLE IF NOT EXISTS billing_outbox_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) NOT NULL UNIQUE,
    event_type VARCHAR(100) NOT NULL,
    aggregate_id VARCHAR(255) NOT NULL,
    tenant_id BIGINT,
    payload TEXT NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_billing_outbox_status ON billing_outbox_events(status);
```

## 2. Concurrency Safety & Optimistic Locking
To prevent lost updates, race conditions between customer self-service actions and background billing reconciliation, `CompanySubscription` utilizes optimistic concurrency control:

```java
@Version
@Column(name = "version", nullable = false)
@Builder.Default
private Long version = 0L;
```

### Verification Evidence
In `Module26SubscriptionLifecycleAndBillingTest.testOptimisticLockingConcurrencySafety`:
1. Two distinct contexts read subscription entity version 0.
2. Context 1 updates the entity and commits, incrementing version to 1.
3. Context 2 attempts to save its stale version 0 entity.
4. Hibernate intercepts the version mismatch and immediately throws `OptimisticLockingFailureException`.
5. Data integrity is guaranteed without costly distributed locks or table locks.

