# MODULE 29: BACKGROUND RECOMMENDATION PROCESSING, SCHEDULING & REFRESH
## FINAL COMPLETION REPORT

**Module Status:** `COMPLETE`  
**Phase:** Phase 6 — Caching, Scheduling & Operational Performance  
**Date of Completion:** 2026-10-17  
**Architecture:** Enterprise Background Job Processing & Scheduling / Spring Boot 3.5.x / Java 21 / PostgreSQL 18.4 / Redis  
**Authoritative Next Module:** **Module 30: High-Concurrency Load & Stress Testing** (verified against [MODULE_01_IMPLEMENTATION_DEPENDENCY_MAP.md](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recommendation-engine/module-01/MODULE_01_IMPLEMENTATION_DEPENDENCY_MAP.md#L124))

---

### 1. Executive Summary

Module 29 establishes a reliable, durable, and distributed-safe background processing and scheduling architecture for recommendation workloads in HirrApp. Prior to Module 29, expensive calculations could block event listeners, without durable retry mechanisms, atomic worker claiming, or automated stale-result refresh.

Module 29 addresses these requirements by introducing:
1. **Durable Task Lifecycle & Persistence**: Stores background workloads in `recommendation_background_tasks` with state transitions (`QUEUED`, `RUNNING`, `RETRY_WAIT`, `COMPLETED`, `FAILED`, `CANCELLED`).
2. **Distributed Lease Claiming**: Implements atomic worker leasing (`lease_token`, `lease_expires_at`, `claimed_by`) to ensure no two workers process the same exclusive task concurrently.
3. **Task Deduplication & Coalescing**: Uses deterministic idempotency keys. Repeated events coalesce into existing active tasks while advancing `sourceDataVersion` and elevating priority, preventing duplicate computation spikes.
4. **Resilient Retry & Backoff Policy**: Automatically classifies transient infrastructure failures versus permanent validation errors, applying exponential backoff with jitter up to a configurable maximum retry count.
5. **Stale Worker Recovery Daemon**: Periodically recovers tasks abandoned by interrupted worker processes.
6. **Integration with Module 27 & Module 28**: Reuses Module 27 domain events to trigger targeted asynchronous workloads and calls Module 28's `RecommendationCacheService` for fine-grained cache invalidation upon completion.
7. **Operational APIs & Observability**: Exposes secured administrative REST endpoints (`/api/v1/recommendations/tasks`) with sanitized DTOs that strip sensitive payloads, passwords, and PII.

---

### 2. Authoritative Roadmap Verification

The authoritative roadmap ([MODULE_01_IMPLEMENTATION_DEPENDENCY_MAP.md](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recommendation-engine/module-01/MODULE_01_IMPLEMENTATION_DEPENDENCY_MAP.md#L124)) defines the sequence:
* **Module 27: Event-Driven Recommendation Updates & Domain Event Integration** *(COMPLETED)*
* **Module 28: Redis Recommendation Caching, TTL & Cache Invalidation** *(COMPLETED)*
* **Module 29: Background Recommendation Processing, Scheduling & Refresh** *(COMPLETED — Current Module)*
* **Module 30: High-Concurrency Load & Stress Testing** *(NEXT)*
  - Stress testing under 500 concurrent recommendation requests.

---

### 3. Existing Infrastructure Reused

Module 29 avoids external messaging brokers (Kafka, RabbitMQ, Quartz) by reusing established Spring Boot and database infrastructure:
1. **Spring Scheduling (`@EnableScheduling`)**: Reused the application's native scheduling daemon to drive polling, lease recovery, and periodic stale refresh cycles.
2. **Spring Concurrency (`ThreadPoolTaskExecutor`)**: Reused Spring's bounded task executor with bounded core (4), max (8), queue (100), `CallerRunsPolicy`, and graceful shutdown hooks.
3. **Module 27 Event System (`RecommendationEventUpdateService`)**: Connected domain events (e.g. `JOB_POSTING_PUBLISHED`, `USER_PROFILE_UPDATED`) to enqueue targeted background tasks asynchronously.
4. **Module 28 Redis Caching (`RecommendationCacheService`)**: Leveraged category-based cache keys, single-flight stampede protection, and targeted eviction requests for cache synchronization.
5. **Database Transaction Boundaries**: Maintained minimal transaction scope for leasing and state transitions while executing expensive recommendation calculations outside long-running database transactions.

---

### 4. Background Task Categories Implemented

| Task Type | Description | Trigger / Source | Primary Action | Cache Impact |
| :--- | :--- | :--- | :--- | :--- |
| `REFRESH_USER_RECOMMENDATIONS` | Targeted recomputation of candidate job recommendations and interest profile | Profile updates, skill changes, manual refresh | Recomputes user profile and invalidates user cache | Evicts `JOB_RECOMMENDATIONS`, `INTEREST_PROFILE` |
| `REFRESH_CANDIDATE_MATCHES` | Recomputes candidate compatibility for a job opening | Job published, job criteria updated | Re-evaluates applicant matches | Evicts `CANDIDATES` cache for target job |
| `REFRESH_INTEREST_PROFILE` | Recomputes behavioral intent classification | Candidate browsing or application signal | Invokes `UserInterestProfilingService` | Evicts `INTEREST_PROFILE` |
| `PURGE_DISMISSED_RECOMMENDATIONS` | Updates recommendation filters after user dismissal | Recommendation feedback/dismissal event | Evicts cached candidate recommendations | Evicts user recommendation feed |
| `SCHEDULED_STALE_REFRESH` | Periodic refresh of recommendation sets exceeding freshness window | Cron schedule (`0 0 */4 * * *`) | Evicts stale recommendation keys | Pattern eviction `hyrrapp:rec:stale:*` |
| `REBUILD_RECOMMENDATION_INDEX` | Rebuilds common job and company recommendation indexes | Administrative trigger or system warmup | Refreshes popular and featured caches | Evicts popular job/company keys |
| `WARM_RECOMMENDATION_CACHE` | Pre-warms top recommendation feeds | Background worker or deployment warmup | Computes top recommendations | Populates Redis cache |
| `MAINTENANCE_PRUNE` | Cleans up completed/terminal task records past retention | Scheduled daemon (`3600000ms`) | Deletes old task rows from database | None |

---

### 5. Task Lifecycle & Persistence Specification

Durable tasks progress through valid states strictly enforced by the service:

```mermaid
stateDiagram-v2
    [*] --> QUEUED: Enqueue (Idempotent Coalesce)
    QUEUED --> RUNNING: Atomic Claim (Lease Token)
    QUEUED --> CANCELLED: Operator / User Cancel
    RUNNING --> COMPLETED: Successful Execution
    RUNNING --> RETRY_WAIT: Transient Failure (Backoff + Jitter)
    RUNNING --> FAILED: Permanent Error / Retries Exhausted
    RUNNING --> RETRY_WAIT: Stale Lease Recovered (Attempts < Max)
    RUNNING --> FAILED: Stale Lease Recovered (Attempts >= Max)
    RETRY_WAIT --> RUNNING: Scheduled Time Arrives
    RETRY_WAIT --> CANCELLED: Operator / User Cancel
    FAILED --> QUEUED: Manual Retry (Admin Only)
    COMPLETED --> [*]: Pruned after Retention Period
    FAILED --> [*]: Pruned after Retention Period
    CANCELLED --> [*]: Pruned after Retention Period
```

#### Invariant Enforcement:
- **No Concurrent Claims**: Only candidate tasks in `QUEUED` or `RETRY_WAIT` with `scheduled_at <= now` can be claimed.
- **Lease Expiration Guard**: A worker holding a lease cannot commit completion or failure if its lease token has expired or been reclaimed.
- **Stale Overwrite Protection**: If `sourceDataVersion` is newer than the version associated with the task, the task calculation adapts to the newer version.

---

### 6. Deduplication, Idempotency & Backpressure

1. **Deterministic Idempotency Key**:
   - Format: `{TASK_TYPE}:{userId}:{companyId}:{jobId}`.
   - If an active task (`QUEUED`, `RUNNING`, `RETRY_WAIT`) already exists with this key, incoming requests coalesce by advancing `sourceDataVersion` and elevating `priority` without inserting redundant database records.
   - When a task reaches a terminal state (`COMPLETED`, `FAILED`, `CANCELLED`), its key is archived with `#archived_{id}` so future scheduled runs can claim the canonical key.
2. **Backpressure & Concurrency Control**:
   - `ThreadPoolTaskExecutor` core pool = 4, max pool = 8, bounded queue = 100.
   - When worker pool is saturated, `CallerRunsPolicy` naturally slows down the scheduling poller, throttling task ingestion without crashing the application.
   - Polling queries use `PageRequest.of(0, batchSize)` to limit database contention.

---

### 7. Failure Recovery & Error Sanitization

1. **Error Classification**:
   - `TRANSIENT_INFRASTRUCTURE` / `TIMEOUT` / `LOCK_CONTENTION`: Temporary network, timeout, or Redis connectivity issues. Eligible for automatic retry with exponential backoff.
   - `PERMANENT_ERROR`: Invalid payloads, `NullPointerException`, or validation failures. Marked immediately as `FAILED` without burning retry budgets.
   - `EXHAUSTED_RETRIES`: Reached `maxAttempts` (default 3).
2. **Exponential Backoff with Jitter**:
   - Delay formula: `Math.min(300, 2^attempts * 5 + jitter_seconds)`.
3. **PII and Secret Sanitization**:
   - All failure messages are sanitized using regex `(?i)(password|secret|token|credential)=[^&\\s]+` replacing with `***`, and capped at 400 characters to prevent log injection and data leakage.

---

### 8. Operational REST APIs & Security

Module 29 exposes administrative controls under `/api/v1/recommendations/tasks`:

| Method | Endpoint | Authorized Roles | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/recommendations/tasks/metrics` | `ADMIN`, `SUPER_ADMIN`, `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER` | Retrieves queue counts by status and worker pool statistics. |
| `GET` | `/api/v1/recommendations/tasks/{taskId}` | `ADMIN`, `SUPER_ADMIN`, `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `USER` | Retrieves sanitized task details. Scoped to caller's user ID for non-admins. |
| `POST` | `/api/v1/recommendations/tasks/enqueue` | `ADMIN`, `SUPER_ADMIN`, `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `USER` | Enqueues a background task. Enforces user scoping for non-admins. |
| `POST` | `/api/v1/recommendations/tasks/{taskId}/cancel` | `ADMIN`, `SUPER_ADMIN`, `COMPANY_OWNER`, `COMPANY_ADMIN` | Cancels pending task. Rejects cancellation for `RUNNING` tasks. |
| `POST` | `/api/v1/recommendations/tasks/{taskId}/retry` | `ADMIN`, `SUPER_ADMIN` | Manually resets a `FAILED` task for immediate execution. |
| `GET` | `/api/v1/recommendations/tasks/failed` | `ADMIN`, `SUPER_ADMIN` | Lists recent failed tasks with sanitized diagnostics. |
| `GET` | `/api/v1/recommendations/tasks/user/{userId}` | `ADMIN`, `SUPER_ADMIN`, `COMPANY_OWNER`, `COMPANY_ADMIN`, `USER` | Retrieves recent tasks for target user (enforces self-only for non-admins). |

---

### 9. Verification & Automated Test Results

#### Unit & Integration Tests (Java / JUnit 5 / Mockito):
- `RecommendationBackgroundTaskServiceTest`: **12 passed, 0 failed, 0 skipped**.
  - `testEnqueueTask_NewTask_Success`
  - `testEnqueueTask_CoalesceExistingActiveTask`
  - `testClaimNextTasks_Success`
  - `testProcessClaimedTask_RefreshUserRecommendations_Success`
  - `testProcessClaimedTask_TransientError_RetryWait`
  - `testProcessClaimedTask_PermanentError_ImmediateFailed`
  - `testProcessClaimedTask_InvalidLeaseToken_Skipped`
  - `testRecoverStaleLeases_Success`
  - `testCancelTask_Queued_Success`
  - `testCancelTask_Running_ThrowsIllegalStateException`
  - `testRetryTask_Failed_Success`
  - `testGetMetrics_Success`
- `RecommendationSchedulerOperationsControllerTest`: **6 passed, 0 failed, 0 skipped**.
  - `testGetSchedulerMetrics`
  - `testGetTaskDetails_Admin_Success`
  - `testEnqueueTask_Success`
  - `testCancelTask_Success`
  - `testRetryTask_Success`
  - `testGetRecentFailedTasks_Success`
- **Total Module 29 Java Tests**: **18 passed, 0 failed, 0 skipped**.

#### Regression Suite (Java / Modules 27–29):
- `RecommendationEventUpdateServiceTest`: 9 passed.
- `RecommendationEventOperationsControllerTest`: 3 passed.
- `RecommendationCacheServiceTest`: 15 passed.
- `RecommendationCacheOperationsControllerTest`: 5 passed.
- `RecommendationCacheKeyBuilderTest`: 6 passed.
- `RecommendationSchedulerOperationsControllerTest`: 6 passed.
- `RecommendationBackgroundTaskServiceTest`: 12 passed.
- **Total Regression Suite**: **50 passed, 0 failed, 0 skipped**.

#### Node.js Contract Tests (`node --test`):
- `src/test/javascript/recommendation-scheduling.test.mjs`: **6 passed, 0 failed, 0 skipped**.
- All recommendation Node.js test files (`recommendation-*.test.mjs` across Modules 21–29): **42 passed, 0 failed, 0 skipped**.

---

### 10. Codebase Inventory & Modified Files

#### Files Created:
1. `src/main/resources/db/manual/V58_1__recommendation_background_tasks_and_scheduling.sql`
2. `src/main/java/com/hyrrapp/modules/recommendation/scheduler/config/RecommendationSchedulingProperties.java`
3. `src/main/java/com/hyrrapp/modules/recommendation/scheduler/config/RecommendationExecutorConfig.java`
4. `src/main/java/com/hyrrapp/modules/recommendation/scheduler/enums/RecommendationTaskType.java`
5. `src/main/java/com/hyrrapp/modules/recommendation/scheduler/enums/RecommendationTaskStatus.java`
6. `src/main/java/com/hyrrapp/modules/recommendation/scheduler/enums/RecommendationTaskFailureCategory.java`
7. `src/main/java/com/hyrrapp/modules/recommendation/scheduler/entity/RecommendationBackgroundTask.java`
8. `src/main/java/com/hyrrapp/modules/recommendation/scheduler/repository/RecommendationBackgroundTaskRepository.java`
9. `src/main/java/com/hyrrapp/modules/recommendation/scheduler/dto/EnqueueRecommendationTaskRequest.java`
10. `src/main/java/com/hyrrapp/modules/recommendation/scheduler/dto/RecommendationTaskDto.java`
11. `src/main/java/com/hyrrapp/modules/recommendation/scheduler/dto/RecommendationSchedulerMetricsDto.java`
12. `src/main/java/com/hyrrapp/modules/recommendation/scheduler/service/RecommendationBackgroundTaskService.java`
13. `src/main/java/com/hyrrapp/modules/recommendation/scheduler/service/impl/RecommendationBackgroundTaskServiceImpl.java`
14. `src/main/java/com/hyrrapp/modules/recommendation/scheduler/RecommendationBackgroundScheduler.java`
15. `src/main/java/com/hyrrapp/modules/recommendation/scheduler/controller/RecommendationSchedulerOperationsController.java`
16. `src/test/java/com/hyrrapp/modules/recommendation/scheduler/service/RecommendationBackgroundTaskServiceTest.java`
17. `src/test/java/com/hyrrapp/modules/recommendation/scheduler/controller/RecommendationSchedulerOperationsControllerTest.java`
18. `src/test/javascript/recommendation-scheduling.test.mjs`
19. `docs/recommendation-engine/module-29/MODULE_29_EXECUTION_STATUS.md`
20. `docs/recommendation-engine/module-29/MODULE_29_COMPLETION_REPORT.md`

#### Files Modified:
1. `src/main/resources/schema.sql` (appended table DDL and indexes with `^^^` delimiter)
2. `src/main/resources/application.yaml` (added `hyrrapp.recommendation.scheduler` configuration defaults)
3. `src/main/java/com/hyrrapp/modules/recommendation/event/service/impl/RecommendationEventUpdateServiceImpl.java` (integrated with Module 29 background task service)

---

### 11. Known Limitations

1. **Worker Affinity**: Individual workers are identified by host runtime and thread name. In Kubernetes environments with pod restarts, lease expiration (default 60 seconds) handles orphaned tasks cleanly.
2. **Sub-second Realtime Rebuilding**: High-frequency candidate swipe actions coalesce into pending background tasks rather than causing instantaneous complete graph re-ranking on every touch, by design to protect database throughput.

---

### 12. Verification of Authoritative Next Module

Verified against [MODULE_01_IMPLEMENTATION_DEPENDENCY_MAP.md](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recommendation-engine/module-01/MODULE_01_IMPLEMENTATION_DEPENDENCY_MAP.md#L124):
* **Next Module:** **Module 30: High-Concurrency Load & Stress Testing**
* **Scope:** Concurrency stress testing under 500 concurrent recommendation requests, stampede protection validation under load, cache warm-up benchmarking, and latency distribution measurement.
