# Module 34 — Notification Persistence & Lifecycle

## 1. Database Schema
Notification delivery states are tracked in the `recruitment_notification_deliveries` table created in `V107_1__recruitment_notifications_background_jobs_and_retries.sql`.

```sql
CREATE TABLE IF NOT EXISTS recruitment_notification_deliveries (
    id BIGSERIAL PRIMARY KEY,
    delivery_ref VARCHAR(64) NOT NULL UNIQUE,
    notification_id BIGINT,
    recipient_user_id BIGINT,
    recipient_email VARCHAR(255) NOT NULL,
    tenant_id BIGINT,
    notification_type VARCHAR(100) NOT NULL,
    channel VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 5,
    next_retry_at TIMESTAMP,
    provider_message_id VARCHAR(255),
    error_category VARCHAR(64),
    failure_reason VARCHAR(1000),
    idempotency_key VARCHAR(128) UNIQUE,
    correlation_id VARCHAR(128),
    is_mandatory BOOLEAN NOT NULL DEFAULT FALSE,
    payload TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    delivered_at TIMESTAMP
);
```

## 2. Delivery Lifecycle State Machine
```
   [CREATED]
       |
       v
   [DELIVERED]  (if immediate in-app / SMTP succeeds)
       |
       +--> (on transient failure) --> [RETRY_SCHEDULED]
                                            |
                                            +--> (retry succeeds) --> [DELIVERED]
                                            |
                                            +--> (attempts exhausted) --> [FAILED] / [DEAD_LETTER]
                                            |
                                            +--> (manual operator cancel) --> [CANCELLED]
```
- **DELIVERED:** External provider or internal inbox confirmed receipt.
- **RETRY_SCHEDULED:** A transient error occurred; a background job has been scheduled with exponential backoff.
- **FAILED / DEAD_LETTER:** Max retry attempts exceeded or a permanent error (e.g. invalid recipient email) occurred.
- **CANCELLED:** An authorized recruiter or system operator cancelled further attempts.

