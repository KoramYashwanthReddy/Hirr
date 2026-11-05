# Notification Usage Accounting Architecture

## 1. Overview & Accounting Principles

The **Notification Usage Accounting Subsystem** provides durable, concurrency-safe tracking and reservation of metered commercial features (e.g. enterprise webhook dispatches, SMS notifications, and custom digests) within the HirrApp Notification Microservice.

### Key Principles:
1. **Durable PostgreSQL Ledger:** Usage state is persisted in `notification_usage_records` and `notification_usage_reservations`, guaranteeing that volatile cache crashes never cause loss of quota consumption history.
2. **Atomic In-Database Verification:** Check-then-act races are eliminated by executing conditional updates directly within PostgreSQL.
3. **Two-Phase Reservation & Compensation:** Quota is reserved prior to dispatch and committed only upon confirmation of delivery attempt, with explicit release/compensation for early failures.
4. **Idempotency Protection:** Repeated client requests or broker event redeliveries sharing an `idempotencyKey` never decrement quota twice.

---

## 2. Relational Schema & Unique Constraints

```sql
CREATE TABLE IF NOT EXISTS notification_usage_records (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    feature_key VARCHAR(64) NOT NULL,
    period_key VARCHAR(32) NOT NULL,
    quota_limit INT NOT NULL DEFAULT 0,
    consumed_count INT NOT NULL DEFAULT 0,
    reserved_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_notif_usage_tenant_feature_period UNIQUE (tenant_id, feature_key, period_key)
);

CREATE TABLE IF NOT EXISTS notification_usage_reservations (
    id BIGSERIAL PRIMARY KEY,
    reservation_id VARCHAR(64) NOT NULL UNIQUE,
    tenant_id BIGINT NOT NULL,
    feature_key VARCHAR(64) NOT NULL,
    idempotency_key VARCHAR(255),
    status VARCHAR(32) NOT NULL,
    units INT NOT NULL DEFAULT 1,
    reserved_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    resolution_reason VARCHAR(255),
    CONSTRAINT uk_notif_usage_res_tenant_idemp UNIQUE (tenant_id, feature_key, idempotency_key)
);
```

---

## 3. Two-Phase Reservation & Lifecycle

```
[Incoming Request]
       |
       v
1. reserveUsage(tenantId, featureKey, units, idempotencyKey)
       |
       +---> Check Idempotency -> Existing active reservation -> return IDEMPOTENT_REPLAY
       |
       +---> Atomic DB Check: (consumed + reserved + units) <= quotaLimit
                |-- Exceeded -> return USAGE_LIMIT_REACHED (HTTP 403)
                |-- Success  -> Insert RESERVED reservation with 10-minute TTL
                                return reservationId
       |
       v
2. Dispatch Operation (e.g. Outbound Webhook / Email Provider)
       |
       +---> Provider Submission Succeeded:
       |        commitUsage(reservationId)
       |        -> Status = COMMITTED, consumed_count += units, reserved_count -= units
       |
       +---> Pre-Submission Validation Failed:
                releaseUsage(reservationId, "PRE_DISPATCH_FAILURE")
                -> Status = RELEASED, reserved_count -= units
```

---

## 4. Idempotency & Retry Safety

When a client or message broker retries a request with the same `idempotencyKey`:
1. `reservationRepository.findByTenantIdAndFeatureKeyAndIdempotencyKey(...)` retrieves the previously allocated reservation.
2. If status is `RESERVED` or `COMMITTED`, the system returns the existing `reservationId` with flag `idempotentReplay = true`.
3. The atomic reservation query is **bypassed**, preventing duplicate billing and ensuring exact-once accounting semantics.

