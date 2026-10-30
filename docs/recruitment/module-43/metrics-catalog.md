# HirrApp Module 43: Recruitment Metrics Catalog

## 1. Overview & Cardinality Protection Rules

Metrics are collected via Micrometer and exposed through Spring Boot Actuator (`/actuator/metrics` and `/actuator/prometheus`).

### Critical Cardinality Protection Rule
To avoid memory exhaustion, metric timeseries explosion, and customer PII leakage:
- **STRICTLY FORBIDDEN AS TAGS:** Candidate email addresses, user IDs, application IDs, candidate full names, phone numbers, free-form notes, salary amounts, and individual tenant IDs.
- **PERMITTED LOW-CARDINALITY TAGS:** Operation names (`operation`), status classes (`outcome`), workflow stages (`stage`), notification types (`type`), and HTTP method/status (`method`, `status_class`).

---

## 2. Recruitment Workflow Metrics

| Metric Name | Type | Description | Permitted Tags |
|---|---|---|---|
| `hyrrapp.recruitment.workflows.total` | Counter | Cumulative recruitment workflow operations | `operation` (`application_submission`, `stage_transition`, `interview_scheduling`, `candidate_evaluation`, `offer_create`, etc.), `outcome` (`SUCCESS`, `CONFLICT`, `VALIDATION_FAILED`, `ERROR`), `stage` (`APPLIED`, `SCREENING`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`) |
| `hyrrapp.recruitment.workflows.duration` | Timer | Latency distribution of workflow executions (p50, p95, max) | `operation`, `outcome`, `stage` |
| `hyrrapp.recruitment.application.submissions.total` | Counter | Total job application submissions | `outcome` (`SUCCESS`, `DUPLICATE`, `VALIDATION_FAILED`, `DEADLINE_PASSED`) |
| `hyrrapp.recruitment.transitions.conflicts.total` | Counter | Optimistic locking collisions and illegal state transitions | `from_stage`, `target_stage`, `conflict_type` (`VERSION_MISMATCH`, `TERMINAL_STATE`, `PRECONDITION_FAILED`, `ILLEGAL_JUMP`) |
| `hyrrapp.recruitment.interview.conflicts.total` | Counter | Interview schedule slot collisions and double-booking attempts | `conflict_reason` (`SLOT_UNAVAILABLE`, `INTERVIEWER_CONFLICT`) |
| `hyrrapp.recruitment.evaluations.total` | Counter | Candidate scorecard evaluations submitted | `stage`, `recommendation` (`STRONG_HIRE`, `HIRE`, `NO_HIRE`), `outcome` (`SUCCESS`, `ERROR`) |
| `hyrrapp.recruitment.offers.total` | Counter | Job offer operations (creation, approval, signing, decline) | `operation` (`offer_create`, `offer_approve`, `offer_accept`, `offer_decline`, `offer_expire`), `outcome` (`SUCCESS`, `CONFLICT`, `ERROR`) |
| `hyrrapp.recruitment.outbox.backlog` | Gauge | Instantaneous count of unpublished recruitment domain events | `subsystem` (`recruitment`) |
| `hyrrapp.recruitment.notifications.total` | Counter | Total candidate/recruiter notifications dispatched | `type` (`EMAIL`, `IN_APP`), `outcome` (`DISPATCHED`, `FAILED`) |

---

## 3. Core Infrastructure & JVM Metrics

| Metric Name | Type | Description | Source / Component |
|---|---|---|---|
| `hyrrapp.http.requests.total` | Counter | Total HTTP requests processed | `HttpRequestObservabilityMetrics` (`method`, `uri`, `status_class`, `outcome`) |
| `hyrrapp.http.requests.duration` | Timer | HTTP request duration distribution | `HttpRequestObservabilityMetrics` |
| `hyrrapp.http.errors.total` | Counter | HTTP 4xx and 5xx error responses | `HttpRequestObservabilityMetrics` |
| `hyrrapp_db_pool_utilization_percent` | Gauge | HikariCP active connections / maximum pool size | `DatabasePoolObservabilityMetrics` |
| `hyrrapp_db_pool_pending_borrowers` | Gauge | Threads queued awaiting a database connection | `DatabasePoolObservabilityMetrics` |
| `hyrrapp_redis_connection_state` | Gauge | Redis connectivity indicator (1 = UP, 0 = Fallback) | `RedisObservabilityMetrics` |
| `jvm.memory.used` / `jvm.memory.max` | Gauge | JVM Heap and Non-Heap memory utilization | Spring Boot Actuator JVM metrics |
| `jvm.gc.pause` | Timer | Garbage collection pause duration | JVM Micrometer GC binder |

---

## 4. Bounded Cardinality Verification Evidence

All tags are validated through unit and integration testing in `RecruitmentObservabilityAndOperationalReadinessTest.java`:
- Confirmed zero user-specific or entity-specific identifiers in tag sets.
- Tag value sets are closed enumerations with fallback to `"unknown"` or `"general"`.

