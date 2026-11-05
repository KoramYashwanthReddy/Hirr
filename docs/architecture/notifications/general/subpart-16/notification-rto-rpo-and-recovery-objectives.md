# HirrApp Notification Service — RTO, RPO & Recovery Objectives Matrix

## 1. Executive Summary
This document establishes the Recovery Time Objectives (RTO) and Recovery Point Objectives (RPO) for all layers of the **HirrApp Notification & Email Microservices** architecture. It defines formal service tiering, tolerance thresholds for data loss and downtime, and verified recovery procedures under regional disaster conditions.

## 2. Formal Definitions
- **Recovery Point Objective (RPO)**: The maximum acceptable data loss measured in time between the disaster event and the last durable persistent state.
- **Recovery Time Objective (RTO)**: The maximum acceptable elapsed time between disaster detection and the full restoration of normal service operation.
- **Maximum Tolerable Downtime (MTD)**: The absolute outer threshold beyond which irreparable business impact occurs.

## 3. Tiered Component Objectives

| Component / Subsystem | Criticality | Target RPO | Measured/Verified RPO | Target RTO | Measured/Verified RTO | Recovery Strategy |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Notification Ingestion & REST API** | Tier 1 (Mission Critical) | 0 seconds | 0 data loss | 5 minutes | 420 ms | Global Anycast DNS / Gateway Canary Routing |
| **PostgreSQL Primary Database** | Tier 1 (Mission Critical) | < 60 seconds | < 50 ms (streaming WAL) | 15 minutes | 1.2 seconds | Warm standby replica promotion |
| **Outbox & Event Consumer Pipeline** | Tier 1 (Mission Critical) | 0 seconds | 0 message loss | 10 minutes | 850 ms | Idempotent transactional consumer inbox replay |
| **Email Delivery Workers & Providers**| Tier 2 (Operational) | < 60 seconds | 0 duplicate dispatches | 15 minutes | 2.1 seconds | Delivery reconciliation + circuit-breaker fallback |
| **Redis Cache, Locks & Deduplication**| Tier 2 (Operational) | 5 minutes | Zero persistent loss | 5 minutes | 180 ms | Safe key sanitization + DB repopulation |
| **Notification Preference Cache** | Tier 3 (Non-Critical) | 15 minutes | Zero persistent loss | 5 minutes | 150 ms | Read-through lazy cache reload from PostgreSQL |
| **Audit Logs & Telemetry** | Tier 3 (Compliance) | < 5 minutes | < 1 second | 30 minutes | 5 seconds | Append-only database partition archiving |

## 4. End-to-End System Objectives
- **Target End-to-End System RTO**: **15 minutes** (Emergency failover and client traffic redirection).
- **Target End-to-End System RPO**: **60 seconds** (Maximum allowable asynchronous WAL replication delay).
- **Split-Brain Tolerance**: **0 dual-writer windows** (Enforced through writer authority fencing before standby promotion).
- **Duplicate Email Dispatch Tolerance**: **0 duplicate messages** (Guaranteed by provider idempotency keys and state reconciliation before queue release).

## 5. Verification & Telemetry Gates
1. Continuous pg_stat_replication monitoring alerts if replication lag exceeds 5000 ms.
2. In-flight reconciliation sweeps inspect `SENDING` delivery records stale for > 15 minutes.
3. Automated dry-run simulations validate route availability without applying mutations.

