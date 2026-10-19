# HirrApp Module 39 — Background Job Scheduling & Retry Orchestration Engine

## Architecture Specification

### 1. Executive Summary
Enterprise SaaS job operations—such as recurring subscription renewals, payment recovery/dunning, invoice document generation and delivery, usage aggregation, reconciliation sweeps, and platform maintenance—require reliable asynchronous background execution.

Module 39 provides a **durable, observable, multi-instance background job scheduling and retry orchestration engine** built natively on Spring Boot and PostgreSQL:
- **Durable Scheduling:** Jobs persist in PostgreSQL (`background_jobs`) with guaranteed survival across application restarts and cluster redeployments.
- **Multi-Worker Concurrency & Lease Fencing:** Prevents overlapping execution across multiple cluster instances using atomic row claims, lease expirations (`claim_until`), unique worker tokens, and incremented fencing tokens (`execution_version`).
- **Resilient Retry Policies:** Exponential backoff with randomized jitter and configurable bounds mitigates downstream thundering-herd effects.
- **Dead-Letter Routing:** Permanent failures and exhausted retry attempts transition to `DEAD_LETTER` with sanitized diagnostic details, preventing infinite retry loops.
- **Abandoned Job Recovery:** Stale worker leases left behind by crashed nodes are detected and reclaimed by `recoverStaleWorkerClaims`.
- **Financial Idempotency Protection:** Integrates with Module 37 distributed idempotency so that retried financial jobs never double-charge customers or duplicate invoices.
- **Super Admin Operations:** Complete operational observability, metrics, paginated job inspection, manual retry, and cancellation.

```mermaid
flowchart TD
    A[Business Command / Cron Trigger] --> B[BackgroundJobSchedulerService]
    B --> C[(PostgreSQL: background_jobs)]
    
    subgraph Multi-Instance Worker Cluster
        D[BackgroundJobOrchestrationEngine - Worker 1]
        E[BackgroundJobOrchestrationEngine - Worker 2]
    end

    C -- "Atomic Batch Claim (FOR UPDATE SKIP LOCKED / Lease)" --> D
    D --> F[JobHandlerRegistry]
    F --> G[Execute JobHandler outside DB Transaction]
    G -- Success --> H[Record SUCCEEDED in DB + Execution History]
    G -- Transient Error --> I[Calculate Backoff + Jitter -> RETRY_WAIT]
    G -- Permanent / Max Retries --> J[Transition to DEAD_LETTER]
    
    K[StaleWorkerRecoveryManager] -- Sweeps claim_until < now --> C
```
