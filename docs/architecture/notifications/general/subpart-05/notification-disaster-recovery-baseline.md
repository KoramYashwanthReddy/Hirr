# Notification Disaster Recovery Baseline Architecture

## 1. System Context & Overview
HirrApp's Notification & Delivery Microservice (`hyrrapp-notification-service`) operates as an event-driven, multi-tenant notification engine responsible for email rendering, in-app inbox management, real-time push (SSE/WebSocket), and delivery tracking.

This baseline architecture defines the disaster recovery posture, infrastructure topology, operational safeguards, and state dependencies across all persistent and semi-persistent storage tiers.

```mermaid
graph TD
    A[Upstream Domain Events] -->|Idempotent Consumer Inbox| B(Notification Service)
    B -->|Canonical Port 5432| C[(PostgreSQL Truth Tier)]
    B -->|Scoped Cache & Locks| D[(Redis Coordination Tier)]
    B -->|Multi-Provider Failover| E[Email Infrastructure SES / SendGrid]
    B -->|SSE / WebSockets| F[User Browsers]
    G[SRE / DR Orchestrator] -->|Guarded Runbooks| B
    G -->|Non-destructive Safe Restore| C
```

---

## 2. Persistent Storage Architecture (PostgreSQL)

### 2.1 Database Topology & Network Port Configuration
- **Authoritative Database**: `hyrrapp_notification`
- **Default Port**: **5432** (canonical PostgreSQL service port).
- **Driver**: PostgreSQL JDBC (`org.postgresql.Driver` in production, H2 with PostgreSQL syntax mode in local unit/integration tests).
- **Connection Pool**: HikariCP with active leak detection (`maxLifetime: 1800000ms`, `connectionTimeout: 30000ms`).

### 2.2 Table Inventory & State Classifications
| Table Name | Recovery Sensitivity | Volume Tier | Retention Horizon |
| :--- | :--- | :--- | :--- |
| `notifications` | High (User Inbox) | High | 90 days active, 1 yr archive |
| `notification_delivery_records` | Critical (Audit & Deduplication) | High | 180 days compliance |
| `notification_consumer_inbox` | Critical (Idempotency) | Medium | 30 days |
| `notification_policies` & versions | Critical (Configuration) | Low | Permanent versioned |
| `company_subscription_projections` | Critical (Entitlement Cache) | Low | Continuous reconciliation |
| `scheduled_jobs` & executions | High (Background Tasks) | Medium | 14 days post-terminal |
| `email_studio_templates` | High (Asset Library) | Low | Permanent versioned |

---

## 3. Ephemeral & Coordination Tier (Redis)

### 3.1 Namespace Isolation & Key Governance
All keys are prefixed strictly under the service namespace to guarantee isolation and prevent cross-service collision:
- **Preference Cache**: `hirr:notification:pref:user:{userId}` (TTL: 300s)
- **Unread Badge Cache**: `hirr:notification:unread:user:{userId}` (TTL: 60s)
- **Distributed Locks**: `hirr:notification:lock:{domain}:{resourceId}` (TTL: 10s–60s)
- **Rate Limit Buckets**: `hirr:notification:ratelimit:company:{companyId}:{window}` (TTL: 60s–3600s)

### 3.2 Non-Negotiable Safety Invariant
Under disaster recovery conditions, commands that indiscriminately clear keys across the cluster (`FLUSHALL` and `FLUSHDB`) are **strictly prohibited**. Redis reconstruction exclusively scans and evicts scoped keys (`notif:*` / `hirr:notification:*`).

---

## 4. Disaster Recovery Modes & State Machine

The service implements an explicit, thread-safe operational recovery state machine governed by `NotificationRecoveryStateService`:

```mermaid
stateDiagram-v2
    [*] --> NORMAL
    NORMAL --> DISPATCH_PAUSED : SRE / Scheduled Maintenance
    NORMAL --> RECOVERY_IN_PROGRESS : Primary DB Outage
    RECOVERY_IN_PROGRESS --> RECONCILIATION_IN_PROGRESS : DB Restored to Point-in-Time T
    RECONCILIATION_IN_PROGRESS --> RECOVERY_VALIDATION : Duplicate Deduplication Complete
    RECOVERY_VALIDATION --> NORMAL : Canary Verification Passed
    DISPATCH_PAUSED --> NORMAL : Dispatch Resumed
```

- **`NORMAL`**: Standard production mode. Dispatch allowed, schedulers active.
- **`RECOVERY_IN_PROGRESS`**: Outbound dispatches and background job sweeps halted.
- **`DISPATCH_PAUSED`**: Administrative pause of channel dispatching.
- **`RECONCILIATION_IN_PROGRESS`**: In-flight events reconciled against delivery records.
- **`RECOVERY_VALIDATION`**: Canary/dry-run validation before traffic resumption.

