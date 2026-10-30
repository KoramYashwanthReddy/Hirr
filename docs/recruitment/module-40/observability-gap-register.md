# Observability Gap Register & Telemetry Verification

## 1. Overview

In distributed architectures, silent failures and lost event deliveries lead to severe operational drift. This register documents the operational metrics, diagnostic logs, correlation identifiers, and observability safeguards verified across Module 40.

---

## 2. Telemetry & Metrics Verification

| Observability Component | Metric / Diagnostic Signal | Source Class / Endpoint | Verified Behavior |
| :--- | :--- | :--- | :---: |
| **Outbox Backlog** | `countByStatus(PENDING)` | `/api/v1/admin/outbox/metrics` | Returns live backlog count and oldest pending age in seconds |
| **Outbox Failure Rate** | `countByStatus(FAILED)` & `countByStatus(DEAD_LETTER)` | `OutboxObservabilityMetrics` | Increments failure counters; records error message |
| **Consumer Inbox Telemetry** | `getConsumerHealth()` | `/api/v1/recruiter/consumer-inbox/health` | Returns breakdown of `PROCESSED`, `RETRY_PENDING`, `QUARANTINED` |
| **Saga Health Telemetry** | `getSagaMetrics()` | `/api/v1/admin/sagas/metrics` | Reports running, completed, compensated, and failed saga counts |
| **Distributed Workflow Health**| `getWorkflowHealth()` | `/api/v1/recruiter/consistency/health` | Discrepancy counts across offer, onboarding, and interview workflows |
| **Correlation Tracking** | `X-Correlation-ID` & `X-Causation-ID` | `CorrelationFilter` / `TransactionalOutboxService` | Propagated from HTTP request into Outbox and Consumer Inbox |
| **Audit Logging** | `AuditAction` & `TenantSecurityAuditLogger` | Security Filters & Service Methods | Records actor ID, tenant ID, outcome, IP address, and correlation ID |

---

## 3. Observability Findings & Verified Coverage

- **Correlation ID Preservation**: Verified in `test23_CorrelationIdPropagationAcrossOutboxAndInbox()` that correlation IDs and causation IDs are persisted within `OutboxEvent` and forwarded into `ConsumerInboxEntity.metadata`.
- **Sensitive Data Masking**: Verified that outbox failure logs and consumer inbox error messages sanitize passwords, JWT tokens, and PII before recording error strings.
- **Zero Unobservable Dead Letters**: Outbox events reaching max retry attempts (5) automatically transition to `DEAD_LETTER` with explicit `failureReason` and timestamp, enabling instant detection via administrative dashboards.

