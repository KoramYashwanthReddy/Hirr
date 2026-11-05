# HirrApp Notification Service — Multi-Region Resilience Architecture

## 1. Architectural Topology & Deployment Strategy
The multi-region architecture for HirrApp's Notification & Email microservice implements a **Primary with Warm Standby (`PRIMARY_WARM_STANDBY`)** model across geographically separated regions:
- **Primary Region (`us-east-1` - N. Virginia)**: Active writer authority, serving live traffic, executing background delivery workers, publishing domain events, and persisting transactional notification state.
- **Warm Standby Region (`us-west-2` - Oregon)**: Continuously receiving asynchronous PostgreSQL streaming replication, running pre-scaled Spring Boot application instances with writer authority disabled (`RegionRole.STANDBY`), maintaining cold consumer threads, and ready for immediate promotion.

```
       [ Global Route 53 / Cloudflare Anycast Gateway ]
                 |                              |
         (Active Traffic)               (Health Checks Only)
                 v                              v
    +-------------------------+    +-------------------------+
    |   Region: us-east-1     |    |   Region: us-west-2     |
    |      (PRIMARY)          |    |     (WARM STANDBY)      |
    |                         |    |                         |
    |  [Notification Pods]    |    |  [Notification Pods]    |
    |    - Writer: YES        |    |    - Writer: NO (Fenced)|
    |    - Dispatchers: ACTIVE|    |    - Dispatchers: PAUSED|
    |            |            |    |            |            |
    |            v            |    |            v            |
    |    [Redis Cluster]      |    |    [Redis Cluster]      |
    |            |            |    |            |            |
    |            v            |    |            v            |
    |    [PostgreSQL Primary] |--->| [PostgreSQL Replica]    |
    |    (Port 5432 - Writable)|wal| (Port 5432 - Read-Only) |
    +-------------------------+    +-------------------------+
```

## 2. Why Not Active-Active Multi-Region?
An Active-Active multi-region topology was formally evaluated and rejected for the following architectural reasons:
1. **Double-Dispatch Risk**: Outbound emails sent via external providers (SendGrid, SES, Mailgun) lack distributed cross-region locking. An active-active write race would result in duplicate email deliveries to candidates and employers.
2. **Distributed Split-Brain & Data Conflict**: Bidirectional asynchronous replication across continents introduces multi-master write conflicts on sequence IDs, notification preference states, and delivery status transitions.
3. **Operational Complexity vs. SLA Needs**: The warm standby architecture satisfies HirrApp's RTO (< 15 mins) and RPO (< 60s) requirements at a fraction of the operational risk and cost.

## 3. Split-Brain Prevention & Regional Writer Authority Fencing
A split-brain condition occurs when both regions believe they possess writer authority simultaneously. To eliminate this hazard, the architecture implements **Deterministic Writer Authority Fencing**:
1. **Fencing Pre-Condition**: Prior to promoting `us-west-2`, the orchestrator or SRE invokes `/api/admin/regional-resilience/fence` on `us-east-1`.
2. **Authority Revocation**: The primary instance transitions to `RegionRole.FENCED`, revoking local writer authority and immediately placing `recoveryStateService` in `DISPATCH_PAUSED`.
3. **Database Guard**: Application database connection pools in fenced regions are restricted to read-only transactions, ensuring zero uncommitted writes can occur during a partition.
4. **Promotion Barrier**: Standby region promotion requires confirmation of primary fencing or an explicit `force=true` flag signed by an authorized SRE.

## 4. Cross-Region Communication & Secrets Parity
- **Configuration Parity**: Tenant notification configuration, feature flags, email provider priorities, and rate limits are replicated continuously via PostgreSQL.
- **Secrets Management**: AWS Secrets Manager / Vault sync replicates JWT signing keys, provider API credentials, and encryption keys across both regions, ensuring valid token verification during failover.

