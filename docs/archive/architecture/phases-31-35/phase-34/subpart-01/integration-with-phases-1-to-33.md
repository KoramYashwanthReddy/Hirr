# HirrApp Module 34 — Integration with Modules 1 to 33

## 1. Overview

Module 34 serves as the central nervous system for HirrApp, binding directly into the foundations and operational surfaces established across Modules 1 through 33. It provides zero-overhead telemetry without altering existing business logic, database tables, or contract schemas.

---

## 2. Integration Points by Preceding Module Group

### 2.1 Modules 1–5: Security, Identity, Multi-Tenancy & Data Protection
- **Correlation & MDC**: `CorrelationFilter` captures `userId` and `tenantId` from authenticated JWTs and injects them into MDC for every log entry and span attribute.
- **Redaction Guardrails**: `SensitiveDataRedactor` redacts passwords, JWT signatures, and OTPs from Module 1–5 auth endpoints.
- **Access Control**: Super Admin RBAC (`ROLE_SUPER_ADMIN`, `ROLE_ADMIN`) secures `/api/v1/observability/**`.

### 2.2 Modules 6–10: Core Recruitment Domain (Jobs, Candidates, Applications)
- **Low-Cardinality Routing**: Parameterized paths (`/api/v1/jobs/{id}`, `/api/v1/applications/{id}`) are recorded via `HttpRequestObservabilityMetrics`.
- **Latency Monitoring**: Application submission and search latencies are timed and evaluated against SLO targets (P95 < 500ms).

### 2.3 Modules 11–15: Interviews, Video Feeds & Real-time Communications
- **Asynchronous Handoff**: `MdcTaskDecorator` propagates correlation IDs into video scheduling thread pools.
- **WebSocket & STOMP Monitoring**: Live session counts and connection health are surfaced via Actuator.

### 2.4 Modules 16–20: Verification, Document Processing & OCR Workflows
- **Trace Context**: Document verification tasks inherit W3C traceparents across asynchronous worker queues.
- **Probe Integration**: Background OCR processor state contributes to subsystem readiness indicators.

### 2.5 Modules 21–25: Notifications, Outbox & Event-Driven Backbone
- **Outbox Pipeline Metrics**: `OutboxObservabilityMetrics` tracks unpublished event lag, feeding the `OutboxPipelineLagElevated` alert rule.
- **Kafka Header Propagation**: `KafkaTracePropagator` serializes W3C traceparents into message envelopes, linking producer and consumer spans across service boundaries.

### 2.6 Modules 26–30: Subscriptions, Entitlements, Metering & Payment Reconciliation
- **Redis Concurrency Monitoring**: Redis quota counters are monitored; fallback mode triggers `BillingRedisFallbackDegraded` (SEV-3 Moderate).
- **Payment Webhook Audit**: Webhook processing spans record payment event status while redacting credit card tokens and CVVs.

### 2.7 Modules 31–32: Recommendation Engine & Governance
- **Scoring Pipeline Telemetry**: Recommendation batch execution times and profile evaluation durations are tracked via timer metrics.
- **Audit Trails**: Fairness evaluation metrics and model version identifiers are linked to trace spans.

### 2.8 Module 33: Workflow Automation, Rule Builder & Emergency Controls
- **Action Execution Metrics**: Workflow action executions (email dispatch, stage transitions) report to `MeterRegistry`.
- **Emergency Kill Switch Telemetry**: When the emergency kill switch is engaged, a SEV-2 alert is generated and logged to the observability audit history.

