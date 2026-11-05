# HirrApp Module 34 — Service Instrumentation Inventory

## 1. Overview

This document catalogues the instrumentation points across HirrApp's microservice components, including synchronous HTTP REST endpoints, asynchronous thread pools, event consumers, transactional outbox handlers, database connections, and cache operations.

---

## 2. Service-by-Service Instrumentation Catalog

### 2.1 API Gateway & Ingress Layer
- **Component**: `CorrelationFilter` (`com.hyrrapp.config`)
- **Type**: Synchronous Servlet Filter (`OrderedFilter.HIGHEST_PRECEDENCE + 5`)
- **Tracing**: Extracts incoming `traceparent` or mints a new 32-character hex trace ID. Sets `X-Request-ID` and `X-Correlation-ID` response headers.
- **Logging**: Injects `requestId`, `correlationId`, `traceId`, `spanId`, and `clientIp` into SLF4J `MDC`.
- **Metrics**: Registers `hyrrapp.http.requests.total`, `hyrrapp.http.requests.duration`, and `hyrrapp.http.errors.total` with normalized route templates.

### 2.2 Asynchronous Tasks & Background Threads
- **Component**: `MdcTaskDecorator` & `TraceContextDecorator` (`com.hyrrapp.common.observability.async`, `com.hyrrapp.common.observability.tracing`)
- **Type**: ThreadPoolExecutor Task Decorator
- **Tracing**: Copies parent `TraceSpan` and active span context into executor threads before dispatch, ensuring asynchronous tasks link to the initiating request.
- **Logging**: Clones MDC key-value pairs (`requestId`, `correlationId`, `userId`, `tenantId`) into worker threads and clears them upon task completion.

### 2.3 Kafka Event Consumer & Producer
- **Component**: `KafkaTracePropagator` (`com.hyrrapp.common.observability.tracing`) & `ReliableKafkaConsumerAdapter`
- **Type**: Messaging Middleware
- **Tracing**: Injects `traceparent` and `tracestate` into Kafka `RecordHeaders`. Consumers extract context to create child `CONSUMER` spans.
- **Metrics**: Records `hyrrapp.kafka.messages.consumed.total`, `hyrrapp.kafka.consumption.duration`, and lag metrics.

### 2.4 Transactional Outbox Pipeline
- **Component**: `OutboxObservabilityMetrics` (`com.hyrrapp.common.observability.metrics`) & `TransactionalOutboxPublishJobHandler`
- **Type**: Scheduled Background Publisher
- **Tracing**: Attaches root span ID to `OutboxEvent` metadata. Publisher creates `PRODUCER` spans during dispatch.
- **Metrics**: Gauges `hyrrapp.outbox.events.pending`, `hyrrapp.outbox.events.published.total`, and `hyrrapp.outbox.publication.latency`.

### 2.5 Relational Database (HikariCP / PostgreSQL)
- **Component**: `DatabasePoolObservabilityMetrics` & `HyrrAppObservabilityHealthIndicator`
- **Type**: Connection Pool Monitoring
- **Metrics**: Gauges `hyrrapp_db_pool_utilization_percent`, `hyrrapp.db.pool.active`, `hyrrapp.db.pool.idle`, `hyrrapp.db.pool.threads_awaiting`.
- **Alerting**: Triggers `HirrAppDatabasePoolSaturation` (SEV-1 Critical) if pool utilization exceeds 85%.

### 2.6 Distributed Cache & Rate Limiting (Redis / In-Memory Fallback)
- **Component**: `RedisObservabilityMetrics` (`com.hyrrapp.common.observability.metrics`)
- **Type**: Data Cache & Concurrency Guard
- **Metrics**: Records `hyrrapp.redis.operations.total`, hit/miss ratios, and connection failure events.
- **Fallback**: Automatically tracks `hirr_billing_redis_fallback_active`. Triggers `BillingRedisFallbackDegraded` (SEV-3 Moderate) when in-memory fallback engages.

---

## 3. Instrumentation Summary Matrix

| Domain Module | Primary Protocol | Context Propagation | Key Telemetry Metric | Redaction Target |
| :--- | :--- | :--- | :--- | :--- |
| **Auth & Identity** | REST / JWT | Header `traceparent` | `hyrrapp.auth.attempts.total` | Passwords, Tokens, OTPs |
| **Jobs & Syndication** | REST / JSON | Header `traceparent` | `hyrrapp.jobs.search.duration` | Contact details |
| **Applications & Pipeline** | REST / Events | Header & Kafka Header | `hyrrapp.applications.submitted` | Resumes, Candidate PII |
| **Billing & Subscriptions** | REST / Webhooks | Header & MDC | `hyrrapp.billing.invoices.total` | Credit cards, CVVs |
| **Recommendations** | REST / Async Engine | Task Decorator | `hyrrapp.recommendations.duration`| Candidate profile scores |
| **Workflow Automation** | Event Driven | Kafka Header & Outbox | `hyrrapp.workflow.actions.total` | Action execution payloads |

