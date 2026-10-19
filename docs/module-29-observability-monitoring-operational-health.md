# Module 29 — Performance, Observability, Monitoring & Operational Health

## 1. Observability Architecture
Module 29 establishes an enterprise observability, telemetry, and health inspection foundation for the Company Verification subsystem in HirrApp. Built with Spring Boot 4.1.1, Spring Security, Micrometer Core, and PostgreSQL 18.4, it delivers operational visibility across synchronous API operations, durable background job queues, status synchronization reconciliation, and connection pool utilization without introducing high tag cardinality or performance regressions.

```
                              ┌───────────────────────────────────────────┐
                              │     Operator / Monitoring Scraper         │
                              └───────┬───────────────────────────┬───────┘
                                      │ Authenticated             │ (Optional)
                                      │ (ADMIN / SUPER_ADMIN)     │ Prometheus Scrape
                                      ▼                           ▼
                        ┌─────────────────────────┐   ┌─────────────────────────┐
                        │   /api/v1/verification/ │   │    /actuator/metrics    │
                        │        operations/*     │   │    /actuator/health     │
                        └─────────────┬───────────┘   └───────────┬─────────────┘
                                      │                           │
                                      ▼                           ▼
┌────────────────────────────────────────────────────────────────────────────────────────┐
│                                  HirrApp Core                                          │
│                                                                                        │
│   ┌───────────────────────────┐   ┌─────────────────────────┐   ┌──────────────────┐   │
│   │   CorrelationFilter       │   │   VerificationMetrics   │   │ HealthIndicators │   │
│   │   & CorrelationContext    │   │     (Micrometer)        │   │ (Jobs, Sync, DB) │   │
│   └─────────────┬─────────────┘   └────────────┬────────────┘   └─────────┬────────┘   │
│                 │                              │                          │            │
│                 ▼                              ▼                          ▼            │
│   ┌───────────────────────────┐   ┌─────────────────────────┐   ┌──────────────────┐   │
│   │ MDC (requestId,           │   │ Counters, Timers,       │   │ Liveness         │   │
│   │      correlationId,       │   │ Gauges (bounded labels) │   │ & Readiness      │   │
│   │      userEmail, jobId)    │   │                         │   │ Groups           │   │
│   └───────────────────────────┘   └─────────────────────────┘   └──────────────────┘   │
│                                                                                        │
│   ┌────────────────────────────────────────────────────────────────────────────────┐   │
│   │           Durable Verification Background Engine (Module 26)                   │   │
│   │           - Queue Depth & Oldest Age Gauges                                    │   │
│   │           - Per-Job Execution Timers & Outcome Counters                        │   │
│   │           - MDC Trace Propagation Across Asynchronous Threads                  │   │
│   └────────────────────────────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────┬──────────────────────────────────────────┘
                                              │
                                              ▼
                               ┌─────────────────────────────┐
                               │     PostgreSQL Database     │
                               │  (HikariCP Connection Pool) │
                               └─────────────────────────────┘
```

---

## 2. Health Endpoints & Readiness Semantics

### Standard Actuator Endpoints
- **Liveness probe (`GET /actuator/health/liveness`)**:
  - Indicates whether the JVM process is alive and responsive.
  - Does **not** depend on external third-party network APIs or optional caches, preventing unnecessary process restarts.
  - Publicly accessible to container orchestrators (`permitAll`).
- **Readiness probe (`GET /actuator/health/readiness`)**:
  - Indicates whether the instance is ready to accept user traffic.
  - Evaluates internal readiness state and mandatory primary database connectivity (`SELECT 1`).
  - Publicly accessible (`permitAll`).
- **Composite health endpoint (`GET /actuator/health`)**:
  - For unauthenticated requests: returns only high-level status `{"status": "UP"}` or `{"status": "DOWN"}` without internal stack traces, system paths, or credential details.
  - For authenticated operators (`ADMIN`, `SUPER_ADMIN`): returns full contributor breakdown including:
    - `verificationBackgroundJobs`: Queue size, processing count, dead-letter count, oldest pending job age in seconds.
    - `verificationStatusSync`: Sync ledger record count and engine state.
    - `companyVerification`: Total verification cases managed, distributed vs local rate-limiting fallback state.
    - `productionHealthIndicator`: DB connectivity, heap memory stats, Redis availability.

---

## 3. Metrics Catalog & Tag Cardinality Rules

### Mandatory Cardinality Safety Rules
1. **Never** include `userId`, `companyId`, `userEmail`, `verificationCaseNumber`, or `documentId` as metric tags.
2. **Never** include raw URLs with path parameters or query strings.
3. **Never** include raw unparsed exception messages.
4. All dynamic tag values are sanitized and strictly validated against bounded enum sets. Values not in the allowed sets are normalized to `"UNKNOWN"`.

### Registered Micrometer Metrics
| Metric Name | Type | Unit | Allowed Tags | Description |
|---|---|---|---|---|
| `hyrrapp.verification.cases.submitted` | Counter | count | — | Total verification cases submitted |
| `hyrrapp.verification.cases.approved` | Counter | count | — | Total verification cases approved |
| `hyrrapp.verification.cases.rejected` | Counter | count | — | Total verification cases rejected |
| `hyrrapp.verification.cases.corrections` | Counter | count | — | Verification cases returned for correction |
| `hyrrapp.verification.cases.resubmitted` | Counter | count | — | Verification cases resubmitted after changes |
| `hyrrapp.verification.cases.transitions` | Counter | count | `from_status`, `to_status`, `outcome` | State transition counts between statuses |
| `hyrrapp.verification.sla.breaches` | Counter | count | `stage` | Verification SLA deadline breaches |
| `hyrrapp.verification.jobs.enqueued` | Counter | count | `job_type` | Total verification background jobs enqueued |
| `hyrrapp.verification.jobs.processed` | Counter | count | `job_type`, `outcome` | Background job execution count |
| `hyrrapp.verification.jobs.duration` | Timer | ms | `job_type`, `outcome` | Execution duration latency percentiles |
| `hyrrapp.verification.jobs.queue_depth` | Gauge | count | — | Current queued background jobs in database |
| `hyrrapp.verification.jobs.dead_letter` | Gauge | count | — | Current dead-lettered background jobs |
| `hyrrapp.verification.jobs.oldest_pending_seconds` | Gauge | seconds | — | Age of the oldest pending scheduled job |
| `hyrrapp.verification.sync.events` | Counter | count | `outcome`, `drift_detected` | Status sync events and drift repairs |
| `hyrrapp.verification.bulk.operations` | Counter | count | `action`, `outcome` | Bulk operations executed |
| `hyrrapp.verification.bulk.items` | Counter | count | `action`, `status` | Bulk items processed |
| `hyrrapp.verification.exports.generated` | Counter | count | `format`, `outcome` | Export artifacts generated |
| `hyrrapp.verification.exports.duration` | Timer | ms | `format` | Export generation duration |

---

## 4. Structured Logging & Correlation IDs
- **Request ID & Correlation ID**: Both `X-Request-ID` and `X-Correlation-ID` headers are supported.
- **Sanitization**: Incoming values are matched against `^[a-zA-Z0-9\-_]{8,64}$`. Any invalid or missing value is replaced with a newly generated UUIDv4.
- **MDC Context**:
  - `requestId`: Safe HTTP request identifier.
  - `correlationId`: Logical correlation identifier across HTTP requests, event bus, and asynchronous workers.
  - `userEmail`: Set automatically upon authenticated JWT validation; redacted/absent for anonymous requests.
  - `jobId` & `jobType`: Injected during background job execution and lease processing.
- **Propagation**:
  - `CorrelationContext.runWithCorrelation(String correlationId, Runnable r)` propagates MDC across thread pool boundaries.
  - Filter guarantees complete MDC cleanup via `CorrelationContext.clear()` in a `finally` block to prevent thread pool leakage.

---

## 5. Dedicated Operational REST APIs
Protected under `@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")`:

### `GET /api/v1/verification/operations/health`
Returns system health, database status, connection pool statistics, background queue depths, status sync status, and JVM memory utilization. Caches results for 5 seconds to eliminate database load from rapid polling.

### `GET /api/v1/verification/operations/metrics`
Returns a live snapshot of all registered verification counters and timers.

### `GET /api/v1/verification/operations/pool`
Returns real-time HikariCP connection pool metrics: `activeConnections`, `idleConnections`, `totalConnections`, `threadsAwaitingConnection`, and `maxPoolSize`.

### `GET /api/v1/verification/operations/alerts`
Evaluates real-time operational thresholds against current queue depth, oldest pending job age, dead-letter count, connection pool saturation, and rate-limiting mode.

---

## 6. Prometheus Alertmanager Configuration
Stored in [prometheus-alerts-verification.yml](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/prometheus-alerts-verification.yml):
- `VerificationJobQueueBacklog`: Queued jobs > 500 for 5m.
- `VerificationJobOldestPendingHigh`: Oldest pending job > 900s (15m).
- `VerificationDeadLetterSpike`: Dead letters > 10.
- `VerificationSlaBreachSurge`: SLA breaches > 20 in 15m.
- `DatabaseConnectionPoolSaturation`: Connection pool active > 90% of max for 2m.
- `VerificationRateLimiterDegraded`: Rate limiter fallback mode active for 5m.

---

## 7. How to Run Automated Tests
```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.12'
& .\mvnw.cmd test -Dtest=VerificationObservabilityTest
```
Run full verification regression suite (Modules 19–29):
```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.12'
& .\mvnw.cmd test "-Dtest=VerificationObservabilityTest,VerificationSecurityAndRetentionTest,VerificationReportingServiceTest,VerificationBackgroundJobServiceTest,CompanyVerificationStatusSynchronizationTest,VerificationSlaServiceTest,VerificationBulkActionServiceTest"
```
