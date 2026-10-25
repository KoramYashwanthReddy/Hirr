# MODULE 23 — DISTRIBUTED TRACING & CORRELATION
## Production-Grade End-to-End Observability for HirrApp

**Project:** HirrApp
**Phase:** E — Observability, Resilience & Runtime Security
**Module:** 23 of 50
**Status:** COMPLETE (PASS)
**Technology Stack:** Java 21, Spring Boot, OpenTelemetry Trace Standards, W3C Trace Context (traceparent), B3 Interop, CloudEvents, SLF4J MDC, JUnit 5, AssertJ

---

### Executive Summary
Module 23 implements consistent end-to-end distributed tracing, trace-context propagation, request correlation, and asynchronous message tracing across HirrApp's microservices and application boundaries. It establishes:
* **W3C Trace Context (`00-{traceId}-{spanId}-{flags}`) Standard:** Universal trace propagation across HTTP ingress, API Gateway, internal service calls, Kafka messaging, and background thread pools.
* **B3 Header Fallback Interoperability:** Backward compatibility with upstream edge proxies sending `X-B3-TraceId` and `X-B3-SpanId`.
* **Correlated Outbox & Kafka Messaging:** Propagation of trace headers (`traceparent`, `X-Correlation-ID`, `X-Causation-ID`) from transactional outbox records to Kafka brokers and consumer inbox handlers.
* **MDC Log Correlation:** Guaranteed correlation of application logs with `traceId`, `spanId`, `correlationId`, `eventId`, and `consumerName` with automatic cleanup to prevent thread leakage.
* **Privacy & Secret Hygiene:** Automated redaction of sensitive credentials (passwords, tokens, cookies, card numbers) from span tags and log attributes.
* **Fail-Safe Export Architecture:** In-memory ring buffer for local diagnostics and automated testing, with non-blocking fail-safe OTLP/HTTP export that never disrupts business requests during collector outages.\n