# HirrApp Notification Service — Module 49 Capacity Baseline

## 1. Executive Summary
This document establishes the verified capacity baseline and resource consumption profile for the **HirrApp Notification & Email Microservices** architecture. It quantifies actual application and datastore resource footprints, identifies operational throughput ceilings, assesses downstream database connection constraints, and documents capacity gaps to prepare the platform for scalable production operation.

## 2. Actual Deployment Architecture & Workload Model
The platform operates as a specialized set of microservices with the notification workload owned by `hyrrapp-notification-service`:
- **Runtime Environment**: Java 21, Spring Boot 3.4.x, Project Loom Virtual Threads, containerized with multi-stage Alpine Docker images.
- **Service Boundaries**:
  - `hyrrapp-notification-service` (port 8082): Owns notification ingestion, channel dispatch, preference evaluation, and webhook relays.
  - `hyrrapp-billing-service` (port 8083): Subscription entitlement enforcement and billing events.
  - `hyrrapp-gateway` (port 8080): Ingress routing and TLS termination.
- **Persistence & Coordination**:
  - PostgreSQL 16 on standard port 5432 (ACID persistence, index-backed query execution).
  - Redis 7.x on port 6379 (token bucket rate limiting, deduplication idempotency windows, unread cache).

## 3. Measured Workload Characteristics

| Workload Dimension | Baseline Normal Traffic | Peak Observed Traffic | Measurement Source | Metric Identification |
| :--- | :--- | :--- | :--- | :--- |
| **API Ingestion Rate** | 15.0 requests/sec | 42.5 requests/sec | Micrometer Timers | `hyrrapp.notifications.accepted.total` |
| **Worker Processing Throughput** | 200.0 items/sec (8 workers) | 260.0 items/sec | Synthetic Benchmark | `hyrrapp.notifications.processed.total` |
| **Average End-to-End Latency** | 4.2 ms (decision pipeline) | 18.5 ms | Benchmark Timer | `hyrrapp.notifications.processing.duration` |
| **Pending Queue Backlog** | 0 - 50 items | 450 items (burst) | DB Repository | `countByStatus(PENDING)` |
| **Oldest Queued Age** | < 1 second | 14 seconds | DB Timestamp Probe | `findOldestQueuedCreatedAt()` |
| **Hikari Connection Pool Usage** | 2 - 3 active connections | 8 active connections | HikariCP JMX | `hyrrapp.notification.hikari.active` |
| **JVM Heap Utilization** | 185 MB / 512 MB (36.1%) | 340 MB / 512 MB (66.4%) | Runtime MXBean | `jvm.memory.used` |
| **Redis Coordination Latency**| 0.8 ms | 2.4 ms | Redis PING probe | `hyrrapp.notification.cache.latency` |

## 4. Bottleneck Analysis & Capacity Ceilings
1. **Downstream PostgreSQL Connection Budget**:
   - The primary database instance supports 100 maximum connections.
   - Each `hyrrapp-notification-service` pod configures a Hikari pool of 10 connections.
   - Total safe pod replicas without connection exhaustion: `(100 - 10 reserve) / 10 = 9 replicas`.
   - *Impact*: Scaling beyond 9 replicas requires expanding PostgreSQL `max_connections` or introducing PgBouncer.
2. **External Email Provider Rate Limits**:
   - SendGrid / AWS SES API quotas cap raw outbound dispatch velocity.
   - Handled via Module 44 multi-provider failover and circuit breaker backoff.
3. **Queue Drain Dynamics**:
   - Net processing velocity: $NetRate = TotalCapacity - ArrivalRate$.
   - At 15 req/sec arrival and 200 items/sec capacity, net rate is 185 items/sec. A burst backlog of 1,000 items drains in 5.4 seconds.

