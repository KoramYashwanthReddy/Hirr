# HirrApp Notification Service — Module 48 Disaster Recovery & Regional Resilience Baseline

## 1. Executive Overview
This document establishes the production disaster recovery (DR) baseline and regional resilience foundation for the **HirrApp Notification & Email Microservices** architecture. It evaluates single-region vulnerability vectors, multi-region operational tradeoffs, writer authority isolation, split-brain protection, and coordinated cross-region failover and failback mechanisms.

## 2. Infrastructure & Service Inventory
The Notification & Email microservice infrastructure comprises the following primary components:
- **Application Services**:
  - `hyrrapp-notification-service` (Java 21, Spring Boot 3.4.x, Virtual Threads, multi-tenant aware).
  - Outbound email delivery connectors (SendGrid, AWS SES, Postmark, Mailgun, SMTP fallback).
  - In-app notification event consumers (WebSocket, SSE, Redis Pub/Sub).
- **Primary Data Store**:
  - PostgreSQL 16 on standard port 5432 (ACID persistence, write-ahead logging (WAL), pg_stat_replication).
  - Schema objects: notifications, notification_delivery_records, notification_delivery_logs, notification_preferences, notification_templates, tenant_notification_configurations, delivery_reconciliation_audit.
- **Cache & Ephemeral Coordination**:
  - Redis 7.x (distributed rate limiting, deduplication idempotency windows, short-lived session token cache, circuit-breaker metrics).
- **Messaging & Event Streaming**:
  - Outbox event publisher and consumer pipeline (Kafka / PostgreSQLTransactional Outbox fallback).

## 3. Disaster Classification & Failure Scenarios
The recovery framework accounts for four severity categories of disaster events:
1. **Transient Component Degradation**:
   - Outbound email provider outages (handled via Module 44 adapter circuit breaking and secondary provider failover).
   - Redis cluster node restarts (handled via Redis Sentinel/Cluster auto-promotion and in-memory cache fallbacks).
2. **Local Availability Zone (AZ) Outage**:
   - PostgreSQL multi-AZ synchronous standby promotion within the primary region (< 60 seconds).
   - Application container redistribution across surviving availability zones.
3. **Catastrophic Regional Failure**:
   - Complete loss of primary AWS/GCP cloud region (e.g., `us-east-1` power, fiber, or control plane collapse).
   - Requires full regional failover to warm standby region (`us-west-2`).
4. **Data Corruption or Ransomware/Logical Deletion**:
   - Accidental truncation or malicious modification.
   - Requires point-in-time recovery (PITR) from WAL archives and cold storage snapshots.

## 4. Operational Baselines & Safety Invariants
- **Port Invariant**: PostgreSQL services strictly operate on standard port 5432 across all environments.
- **Data Protection Invariant**: Automated recovery routines must NEVER issue unverified `DROP DATABASE`, `TRUNCATE`, or wide unchecked `DELETE` statements.
- **Zero Double-Dispatch Invariant**: Standby regions MUST NOT dispatch uncommitted or duplicate transactional notifications. Writer authority gating must precede queue consumption resumption.
- **Auditability Invariant**: Every transition of regional role (`PRIMARY`, `STANDBY`, `FAILOVER_IN_PROGRESS`, `FAILBACK_IN_PROGRESS`, `FENCED`) and recovery mode (`NORMAL`, `DRAINING`, `DISPATCH_PAUSED`, `RECOVERY_ONLY`, `DEGRADED`) is immutably logged with actor, timestamp, preflight metrics, and justification.

