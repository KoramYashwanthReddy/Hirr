# Notification Service Recovery Objectives & SLAs

## 1. Executive Summary & Recovery Metrics

The HirrApp Notification and Email Microservices architecture defines explicit business continuity thresholds based on data criticality, regulatory notification delivery SLAs, and operational resilience.

| Metric | Target Objective | Maximum Tolerable | Measurement Mechanism |
| :--- | :--- | :--- | :--- |
| **RTO (Recovery Time Objective)** | **< 15 minutes** | 30 minutes | Alert firing to service canary health pass |
| **RPO (Recovery Point Objective)** | **< 5 minutes** | 15 minutes | WAL archiving / last persistent transaction gap |
| **MTTR (Mean Time to Recover)** | **< 20 minutes** | 45 minutes | Disaster declaration to normal traffic restoration |
| **Duplicate Delivery Tolerance** | **0% (Zero)** | 0% | Strictly 0 duplicate emails sent to users |

---

## 2. Disaster Classification Matrix

```mermaid
flowchart TD
    D1[Disaster Detected] --> Cat{Severity Level}
    Cat -->|Level 1| S1[Transient Node Failure<br/>Container Crash]
    Cat -->|Level 2| S2[Redis Coordination Outage<br/>Cache / Lock Failure]
    Cat -->|Level 3| S3[PostgreSQL Standby Failover<br/>Database Instance Loss]
    Cat -->|Level 4| S4[Catastrophic DB Corruption<br/>Full Point-In-Time Restoration]

    S1 --> R1[Container Auto-Restart<br/>RTO < 2 min, RPO = 0]
    S2 --> R2[Degrade to In-Memory Fallback<br/>RTO < 5 min, RPO = 0]
    S3 --> R3[Promote Read Replica<br/>RTO < 10 min, RPO < 1 min]
    S4 --> R4[Execute Guarded Restoration & Reconciliation<br/>RTO < 15 min, RPO < 5 min]
```

---

## 3. Disaster Scenarios & Recovery Strategies

### Scenario 1: Transient Microservice Container Failure
- **Symptom**: Pod crash, out-of-memory container termination, or host reboot.
- **Data Impact**: In-flight HTTP requests fail gracefully with 503; active database transactions roll back via ACID boundaries.
- **Recovery Path**: Kubernetes/Docker restarts container. Hikari connection pool re-establishes connections to PostgreSQL on port 5432. Background scheduler claims stale leases after 60s lease timeout.
- **RTO / RPO**: RTO < 60s, RPO = 0.

### Scenario 2: Redis Coordination Tier Failure
- **Symptom**: Redis node unreachable, timeout exceptions, network partition.
- **Data Impact**: No persistent loss; caches and locks become temporarily unavailable.
- **Recovery Path**: `NotificationCacheService` immediately triggers circuit breaker fallback to internal bounded LRU in-memory cache. Authoritative PostgreSQL queries fulfill cache misses. `NotificationDistributedLockService` fail-safes to database advisory fencing tokens.
- **RTO / RPO**: RTO = 0 (instant graceful degradation), RPO = 0.

### Scenario 3: PostgreSQL Primary Loss / Standby Promotion
- **Symptom**: Unrecoverable hardware or OS failure on primary database node.
- **Data Impact**: Unreplicated WAL transactions in the last replication window (< 5 seconds).
- **Recovery Path**: SRE initiates standby promotion. Service updates JDBC connection or DNS pointer. Service enters `RECONCILIATION_IN_PROGRESS` to reconcile in-flight outbox/inbox records.
- **RTO / RPO**: RTO < 10 minutes, RPO < 5 minutes.

### Scenario 4: Database Corruption & Full Logical Restoration
- **Symptom**: Accidental deletion, disk corruption, or unrecoverable software defect.
- **Data Impact**: Database restored from validated backup point $T_{backup}$.
- **Recovery Path**:
  1. Set service mode to `RECOVERY_IN_PROGRESS` (dispatches halted).
  2. Validate backup manifest and SHA-256 dump checksum via `PostgreSqlRestorationValidator`.
  3. Verify non-destructive target environment isolation with `-IsolatedConfirmation`.
  4. Restore PostgreSQL schema and data.
  5. Transition service to `RECONCILIATION_IN_PROGRESS` and execute `NotificationDeliveryReconciliationService.reconcileInFlightDeliveries()`.
  6. Sanitize Redis caches via `NotificationCacheReconstructionService` without `FLUSHALL`.
  7. Transition mode to `RECOVERY_VALIDATION`, run canary dispatches, and return to `NORMAL`.
- **RTO / RPO**: RTO < 15 minutes, RPO < 15 minutes.

