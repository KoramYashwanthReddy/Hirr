# Database Architecture & Persistence Strategy

## 1. Architectural Principles

HirrApp strictly enforces enterprise database reliability patterns to guarantee ACID compliance, multi-tenant isolation, and data integrity:

1. **Explicit Single-Writer Principle**: Each database table has exactly one authoritative service or module responsible for mutations. Direct cross-domain SQL writes are prohibited.
2. **Transactional Outbox & Inbox**: All inter-service state propagation utilizes transactional outbox events written in the same database transaction as the entity mutation, eliminating distributed two-phase commit (2PC) failures.
3. **Optimistic Locking & Concurrency Hardening**: High-traffic counters (such as `applications_count` and `saved_count` on `job_postings`) use atomic SQL increments (`UPDATE ... SET count = count + 1 WHERE ...`) or optimistic locking (`@Version`) to prevent lost updates under concurrent submissions.
4. **Strict Isolation of Production / Developer Databases**: Local development strictly separates the developer's normal database on host port 5432 from test containers on port 5433. Tests are blocked from ever touching host port 5432.

---

## 2. Environment Topology & Safety Isolation

```
+---------------------------------------------------------------------------------------+
| Local Development Database Topology                                                   |
+---------------------------------------------------------------------------------------+
| Host Port 5432 (Local PostgreSQL)                                                    |
| • Database: HyrrApp                                                                   |
| • Target: Manual developer testing, local monolith runtime                          |
| • Protection: Fail-closed safety filter in PostgresTestEnvironment forbids test runs  |
+---------------------------------------------------------------------------------------+
| Host Port 5433 / Container Service (Isolated CI Runner)                               |
| • Database: hirrapp_test                                                              |
| • Target: Isolated PostgreSQL integration verification                               |
| • Suite: 43 test methods (7 safety checks + 36 PostgreSQL-dependent tests)            |
| • Isolation: Fresh container instance per test cycle, zero pollution                  |
+---------------------------------------------------------------------------------------+
```

---

## 3. Schema Governance & Migration Standards

HirrApp maintains relational schema integrity through structured SQL migrations:
- **Baseline Schema**: `src/main/resources/schema.sql` defining foundational tables, primary keys, and foreign keys.
- **Manual Versioned Increments**: `src/main/resources/db/manual/` containing incremental scripts (`V1__` through `V74__`).
- **Flyway Transition Path**: Scheduled in migration roadmap Wave 2 to convert all manual increments into automated, checksummed Flyway migrations with dry-run CI validation.

### Transactional Outbox Schema
```sql
CREATE TABLE IF NOT EXISTS outbox_events (
    id VARCHAR(64) PRIMARY KEY,
    aggregate_type VARCHAR(64) NOT NULL,
    aggregate_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(128) NOT NULL,
    payload JSONB NOT NULL,
    tenant_id VARCHAR(64),
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at TIMESTAMP WITH TIME ZONE,
    retry_count INT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_outbox_events_status_created ON outbox_events(status, created_at);
```

---

## 4. Payment Webhook Deduplication Ledger

To satisfy payment gateway requirements (Razorpay, Stripe) and guarantee idempotency, the billing subsystem enforces a dedicated payment ledger:
- **Unique Constraint**: `UNIQUE(idempotency_key)` on payment transaction records.
- **Atomic Insertion**: Replayed webhook events hit the unique constraint and return the previously completed transaction record without executing duplicate account credits.
- **Freshness Window**: Webhook timestamps older than 5 minutes (`300,000 ms`) are rejected immediately before database interaction.
