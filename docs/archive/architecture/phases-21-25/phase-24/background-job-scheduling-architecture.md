# Module 24 — Background Job and Scheduling Service Architecture

## 1. Architectural Purpose & Scope

Module 24 establishes a distributed, durable, concurrency-safe background job and scheduling subsystem within `services/hyrrapp-notification-service` (`com.hyrrapp.notification`). It coordinates:

1. **Durable Database-Backed Job Persistence**: Complete survival of scheduled tasks across application restarts, worker crashes, and database transient disconnects.
2. **Lease-Based Worker Coordination & Fencing Tokens**: Safe job claiming across multiple service instances using atomic PostgreSQL updates and monotonic fencing tokens to prevent zombie workers from finalizing recovered jobs.
3. **Automated Reminders & Multi-Stage Re-Evaluations**: Execution of recruitment and interview reminders with mandatory pre-dispatch verification of recipient suppression (Module 22), consent opt-outs (Module 15/17), and quiet hours (Module 23).
4. **Crash Recovery & Stale Lease Sweeper**: Autonomous identification and recovery of abandoned `RUNNING` jobs following node termination.
5. **Controlled Exponential Retries & Escalation**: Bounded backoff with randomized jitter for transient network failures, and alerting on overdue/exhausted tasks.
6. **Operational Governance**: Super Admin visibility, queue statistics, manual sweeps, and audit tracking.

---

## 2. End-to-End System Architecture

```mermaid
flowchart TD
    subgraph Microservices["Producing Microservices Layer"]
        InterviewSvc["hyrrapp-interview-service"]
        AppSvc["hyrrapp-application-service"]
        SuperAdminUI["Super Admin Notification Control Center"]
    end

    subgraph InternalApi["Internal & Administrative APIs"]
        InternalJobCtrl["InternalBackgroundJobController\n(/internal/v1/background-jobs)"]
        AdminJobCtrl["AdminBackgroundJobController\n(/api/v1/admin/background-jobs)"]
    end

    subgraph SchedulerCore["Scheduler & Execution Core"]
        SchedulerService["BackgroundJobSchedulerService\n(Sweeper, Claimer, Lease Manager)"]
        ExecutionService["BackgroundJobExecutionService\n(Pre-Flight Policy & Side Effects)"]
        RecoverySweeper["Stale Job Recovery Coordinator"]
    end

    subgraph DownstreamPolicy["Pre-Dispatch Verification (Modules 15, 22, 23)"]
        SuppressionCheck["EmailSuppressionAndRecoveryService\n(Module 22)"]
        ConsentCheck["NotificationConsentPolicyEvaluator\n(Module 15)"]
        QuietHoursCheck["QuietHoursEvaluationService\n(Module 23)"]
    end

    subgraph Persistence["Dedicated Database (Port 5440)"]
        JobsTable[("scheduled_jobs")]
        AuditTable[("scheduled_job_executions")]
        NotifTable[("notifications")]
    end

    InterviewSvc -->|POST /schedule /cancel-by-entity| InternalJobCtrl
    AppSvc -->|POST /schedule| InternalJobCtrl
    SuperAdminUI -->|GET /stats, POST /trigger-sweep| AdminJobCtrl

    InternalJobCtrl --> SchedulerService
    AdminJobCtrl --> SchedulerService

    SchedulerService -->|Atomic Claim & Fencing| JobsTable
    SchedulerService --> ExecutionService
    RecoverySweeper -->|Scan Expired Leases| JobsTable

    ExecutionService --> SuppressionCheck
    ExecutionService --> ConsentCheck
    ExecutionService --> QuietHoursCheck
    ExecutionService -->|Idempotent Dispatch| NotifTable
    ExecutionService -->|Audit Log| AuditTable
```

---

## 3. Service Boundaries and Data Ownership

- **Microservice Boundary**: In accordance with HirrApp architecture, scheduling and background dispatch capabilities belong directly inside `services/hyrrapp-notification-service`.
- **Database Ownership**: All scheduled job records reside in the dedicated notification database schema (`hyrrapp_notification_db` on port 5440). No direct writes to other service databases occur.
- **Port 5432 Preservation**: The monolith's PostgreSQL instance on port 5432 remains completely isolated and untouched.
- **Delivery Guarantees**: Provides at-least-once durable execution with strict application-level deduplication and downstream notification idempotency (`idempotency_key`). Exactly-once execution across distributed networks is never claimed.

