# HirrApp Module 43: Observability & Operational Readiness Inventory

## 1. Executive Summary

This inventory details the operational visibility, telemetry, metrics, structured logging, health indicators, and alert coverage across the HirrApp Recruitment subsystem. 

Every component is classified into one of the mandated statuses:
- **Implemented and Verified**
- **Implemented but Unverified**
- **Partially Implemented**
- **Missing**
- **Blocked by Infrastructure or Access**

---

## 2. Component & Workflow Observability Matrix

| Component / Workflow | Current Implementation | Available Telemetry (Logs / Metrics / Traces) | Primary Operational Failure Modes | Missing Instrumentation | Proposed & Implemented Improvements | Security & Privacy Protections | Verification Status |
|---|---|---|---|---|---|---|---|
| **JVM Process & Runtime** | Spring Boot Actuator, `HyrrAppLivenessProbeIndicator` | JVM memory usage, GC pauses, thread count, liveness probe | Out of memory (OOM), thread deadlock | Direct memory monitoring | Process liveness strictly decoupled from DB / Redis dependencies | No system secrets exposed | **Implemented and Verified** |
| **HTTP Request Processing** | `CorrelationFilter`, `HttpRequestObservabilityMetrics` | Request count, duration timer, error counter, MDC (`traceId`, `correlationId`, `clientIp`) | Slow endpoints, elevated 5xx errors, correlation dropouts | Route normalization for edge cases | Low-cardinality URI template normalization and status class tagging | Headers sanitized; no unescaped client input | **Implemented and Verified** |
| **Database & HikariCP Pool** | PostgreSQL 16 on 5432, HikariCP pool (size 10), `DatabasePoolObservabilityMetrics` | Active, idle, pending connections, acquisition latency | Pool exhaustion, connection leak, connection timeout | Per-query execution latency histogram | Read-only lightweight health check query (`SELECT 1` / `repo.count()`) | Zero SQL bind parameter logging; passwords redacted | **Implemented and Verified** |
| **Redis & Cache Layer** | Lettuce driver, `RedisObservabilityMetrics`, memory fallback | Connection state, cache hit/miss, fallback active gauge | Redis node crash, network partition, timeout | Granular command-level latency | Automatic fallback to local concurrent memory cache on disconnection | In-memory cache bounded with eviction to prevent heap explosion | **Implemented and Verified** |
| **Transactional Outbox Engine** | `TransactionalOutboxService`, `OutboxObservabilityMetrics`, `outbox_events` table | Backlog count gauge, oldest event age, dispatch rate, retry count | Outbox poller stuck, backlog buildup, poison pills | Dead-letter auto-archival telemetry | Dynamic gauge `hyrrapp.recruitment.outbox.backlog` updated on each poll | Event payloads sanitized; sensitive tokens omitted | **Implemented and Verified** |
| **Recruitment Subsystem Health** | `RecruitmentSubsystemHealthIndicator` | `/actuator/health` under `recruitmentSubsystem` | DB unreachable, outbox backlog accumulation | Custom health group mapping | Non-blocking health indicator reporting `HEALTHY`, `DEGRADED`, or `DOWN` | Secrets redacted; no candidate details in health response | **Implemented and Verified** |
| **Candidate Application Submission** | `JobApplicationServiceImpl`, `RecruitmentObservabilityMetrics` | `hyrrapp.recruitment.application.submissions.total` (tags: `outcome`), workflow timer | Duplicate submission, validation error, rate limit | Granular rejection category breakdown | Standardized submission counter and latency distribution | Candidate emails and phones strictly excluded from metric labels | **Implemented and Verified** |
| **Stage Machine Transitions** | `ApplicationLifecycleEngineImpl`, `RecruitmentObservabilityMetrics` | `hyrrapp.recruitment.transitions.conflicts.total` (tags: `from_stage`, `target_stage`, `conflict_type`) | Optimistic lock collision, illegal backwards jump, missing reason code | State transition transition duration timer | Dedicated conflict counter tracking version mismatches and invalid transitions | Sanitized actor email and role recorded in structured MDC | **Implemented and Verified** |
| **Interview Scheduling** | `InterviewServiceImpl`, `InterviewRepository`, `RecruitmentObservabilityMetrics` | `hyrrapp.recruitment.interview.conflicts.total` | Room/interviewer double booking, availability overlap | Calendar webhook sync latency | Dedicated slot collision counter | Interview notes and candidate contact info excluded from telemetry | **Implemented and Verified** |
| **Candidate Evaluation Scorecards** | `CandidateEvaluationRepository`, `RecruitmentObservabilityMetrics` | `hyrrapp.recruitment.evaluations.total` (tags: `stage`, `recommendation`, `outcome`) | Missing scorecard submissions, unauthorized review | Reviewer latency metrics | Scorecard count by stage and recommendation (`STRONG_HIRE`, `HIRE`, `NO_HIRE`) | Reviewer identity kept as surrogate ID; feedback notes scrubbed | **Implemented and Verified** |
| **Job Offer Lifecycle** | `CandidateOfferServiceImpl`, `RecruitmentObservabilityMetrics` | `hyrrapp.recruitment.offers.total` (tags: `operation`, `outcome`) | Expired offer, conflicting compensation approval | Counter-offer negotiation duration | Offer lifecycle counter tracking creation, approval, and acceptance | Compensation amounts and currency symbols excluded from metric dimensions | **Implemented and Verified** |
| **Recruitment Structured Logging** | `RecruitmentOperationalLogger`, `SensitiveDataRedactor` | Log pattern with `[RECRUITMENT-OP]`, MDC correlation, duration, surrogate IDs | Log injection, PII leak, credential leak | Centralized log shipper (e.g. Fluentbit/Loki) | Centralized structured logger with automated regex redaction | Regex masking of passwords, JWTs, tokens, emails, credit cards | **Implemented and Verified** |
| **Operational Alerting Engine** | `AlertEvaluationEngine`, `RecruitmentAlertConfiguration` | `AlertRule`, `AlertEvent` (states: `FIRING`, `RESOLVED`) | Alert storm, metric threshold drift | PagerDuty / Webhook external integration | 5 core recruitment rules registered with severity, threshold, and runbook URL | Zero tenant data in alert metadata | **Implemented and Verified** |
| **Centralized APM Platform** | OpenTelemetry collector / Prometheus remote write / Datadog agent | Local Micrometer registries and Actuator endpoints | Network isolation from external cloud telemetry | Direct cloud exporter config | Prometheus-compatible Micrometer endpoints on `/actuator/metrics` | N/A (local environment) | **Blocked by Infrastructure (Production-only)** |

