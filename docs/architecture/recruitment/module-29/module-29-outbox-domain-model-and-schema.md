# Module 29: Outbox Domain Model & PostgreSQL Schema

## 1. Domain Model: `OutboxEvent`
The outbox event entity represents an immutable, CloudEvents-compliant domain event staged for reliable downstream distribution.

```java
public class OutboxEvent {
    private Long id;
    private String eventId;          // UUID v4 idempotency identity
    private EventType eventType;     // Canonical event identifier
    private String aggregateType;    // Aggregate root name (HIRING_DECISION, JOB_OFFER, etc.)
    private Long aggregateId;        // Aggregate root primary key
    private Long userId;             // Triggering user id
    private String tenantId;         // Multi-tenant isolation key (companyId)
    private String correlationId;    // End-to-end tracing identifier
    private String causationId;      // Parent event triggering this action
    private Integer eventVersion;    // Schema contract version
    private Long aggregateVersion;   // Optimistic concurrency version
    private String payload;          // Serialized JSON contract
    private OutboxStatus status;     // PENDING, PROCESSING, PROCESSED, FAILED, DEAD_LETTER
    private int attemptCount;        // Retries attempted
    private LocalDateTime availableAt; // Backoff readiness timestamp
    private LocalDateTime occurredAt;  // Transaction timestamp
    private LocalDateTime processedAt; // Publication completion timestamp
    private String failureReason;    // Error diagnostic message
    private String claimToken;       // Worker instance lease identity
    private LocalDateTime claimUntil;// Lease deadline
}
```

## 2. Table Schema & High-Throughput Indexing
```sql
CREATE TABLE IF NOT EXISTS outbox_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) NOT NULL UNIQUE,
    event_type VARCHAR(50) NOT NULL,
    aggregate_type VARCHAR(50) NOT NULL,
    aggregate_id BIGINT NOT NULL,
    user_id BIGINT,
    tenant_id VARCHAR(128),
    correlation_id VARCHAR(128),
    causation_id VARCHAR(128),
    event_version INTEGER DEFAULT 1,
    aggregate_version BIGINT,
    payload TEXT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    attempt_count INTEGER NOT NULL DEFAULT 0,
    available_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    occurred_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    last_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    failure_reason VARCHAR(1000),
    claim_token VARCHAR(64),
    claim_until TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Indexes for performance & scaling
CREATE INDEX IF NOT EXISTS idx_outbox_events_recruitment_claim
    ON outbox_events (status, available_at, claim_until)
    WHERE status IN ('PENDING', 'FAILED');

CREATE INDEX IF NOT EXISTS idx_outbox_events_tenant_agg
    ON outbox_events (tenant_id, aggregate_type, aggregate_id);
```

