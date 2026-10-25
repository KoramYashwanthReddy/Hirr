# MODULE 05 ACCEPTANCE MATRIX & SIGN-OFF CRITERIA

## 1. Compliance Matrix

| Requirement ID | Specification Requirement | Implemented Mechanism | Verification Evidence | Status |
|---|---|---|---|---|
| **REQ-05-01** | Spring Boot Actuator baseline across services | Standardized Actuator configured in `pom.xml` across all modules. Exposes `/actuator/health`, `/actuator/info`, `/actuator/prometheus`. | `SharedObservabilityAndCorrelationTest.testObservabilityHealthIndicatorReportsOperationalStatus` | **ACCEPTED** |
| **REQ-05-02** | Structured Logging with consistent timestamps, severity, and context | `CorrelationFilter` (monolith) and `CorrelationAndTraceFilter` (`hyrrapp-common`) format completion logs with method, route template, status, duration, and IDs. | Log outputs in `services/target/surefire-reports` and `Module05ObservabilityAndTracingGuardrailTest` | **ACCEPTED** |
| **REQ-05-03** | Sensitive Data Redaction | `SensitiveDataRedactor.java` redacts JWTs, passwords, OTPs, API keys, credit cards, CVVs, emails, and database URLs. | `testSensitiveDataRedactorMasksCredentials` & `testSensitiveDataRedaction` passed | **ACCEPTED** |
| **REQ-05-04** | Distributed Tracing with W3C Trace Context | `W3CTraceContext.java` parses `traceparent: 00-{traceId}-{spanId}-{flags}`, validates non-zero identifiers, and derives child spans. | `testW3CTraceContextParsingAndSpanGeneration` & `testW3CTraceContextHierarchy` passed | **ACCEPTED** |
| **REQ-05-05** | Trace Context Propagation at Gateway | `GatewayForwardingService.java` preserves incoming `traceparent` or generates valid W3C header and forwards to downstream services. | `GatewayServiceIntegrationTest` (6 tests passed) | **ACCEPTED** |
| **REQ-05-06** | Trace Context Propagation in REST Clients | `InternalServiceRequestInterceptor.java` attaches child `traceparent` to all outgoing inter-service HTTP requests. | `CommonContractsAndCommunicationTest.testInternalClientAttachesCorrelationHeaders` passed | **ACCEPTED** |
| **REQ-05-07** | Trace Context in Asynchronous Workers & Events | `MdcTaskDecorator.java` propagates context to async worker threads; `EventEnvelope<T>` carries `traceId` and `correlationId`. | `testMdcTaskDecoratorPropagatesToAsyncThreads` passed | **ACCEPTED** |
| **REQ-05-08** | Inter-Service Communication Metrics | `InternalCommunicationMetrics.java` records requests, duration distribution, timeouts, failures, and retries with bounded tags. | `testInternalCommunicationMetricsLatencyAndTags` & `testInternalCommunicationMetricsTimeoutsAndFailures` passed | **ACCEPTED** |
| **REQ-05-09** | Background Processing & Outbox Metrics | `OutboxObservabilityMetrics.java` tracks outbox backlog gauge, oldest event age gauge, dispatches, retries, and dead-letter quarantine. | `testOutboxObservabilityMetricsBacklogAndDispatches` passed | **ACCEPTED** |
| **REQ-05-10** | Low-Cardinality Metric Tagging | `UriTemplateNormalizer.java` converts dynamic paths to static templates (`/api/jobs/{id}`); sanitizes tag values to length <= 40. | `testHttpRequestMetricsLowCardinalityNormalization` passed | **ACCEPTED** |
| **REQ-05-11** | Health, Liveness, and Readiness Semantics | `ServiceDependencyHealthIndicator.java` tests DB with 2s timeout. DB outage degrades readiness while keeping process liveness UP. | `CommonContractsAndCommunicationTest.testObservabilityHealthContributorReportsStatus` passed | **ACCEPTED** |
| **REQ-05-12** | Protection of Management Endpoints | Sensitive management endpoints (`env`, `beans`, `heapdump`) disabled by default; Gateway strips internal spoof headers. | Gateway filter tests verify `/internal/**` external access blocked with HTTP 403 | **ACCEPTED** |
| **REQ-05-13** | Alerting Rules & SLIs | Defensible SLIs defined for Availability, Latency, Outbox lag, and DB saturation. Prometheus alert rules provided. | Fully documented in `alerting-and-sli.md` | **ACCEPTED** |
| **REQ-05-14** | Safe Failure Diagnostics | Diagnostics documented for downstream timeouts, outbox stalls, auth failures, and DB saturation with zero credential exposure. | Documented in `failure-diagnostics.md` | **ACCEPTED** |
| **REQ-05-15** | Working Tree & Database Safety | Zero tests executed against host port 5432; isolated H2 in-memory databases used; zero git reset/clean; all user files preserved. | Confirmed via `git status` and test execution logs | **ACCEPTED** |

---

## 2. External Infrastructure Blockers & Dependencies

The following external observability infrastructure components are required for live visualization in production but are neither bundled nor running in this repository's local environment:

1. **OpenTelemetry Collector / Jaeger / Grafana Tempo:**
   * **Status:** Local codebase generates and propagates W3C trace context, but no distributed tracing backend daemon is running locally.
   * **Resolution:** Local test coverage verifies context propagation; production deployment configuration provided via standard Spring Boot Actuator/OTLP properties (`management.otlp.tracing.endpoint`).
2. **Prometheus Server & Grafana Dashboards:**
   * **Status:** Applications expose metrics via Micrometer and `/actuator/prometheus`, but no local Prometheus server or Grafana container is actively scraping metrics.
   * **Resolution:** Sample Prometheus alerting rules and dashboard queries documented in `alerting-and-sli.md`.
3. **Log Aggregator (Elasticsearch / OpenSearch / Loki):**
   * **Status:** Application writes structured logs to stdout / file; external log shipping agent (FluentBit/Promtail) is an infrastructure deployment dependency.

---

## 3. Module 06 Readiness

With Module 05 complete, the platform is prepared for **Module 06 — Service Discovery, Configuration & Resilient Inter-Service Communication**:
* All services possess consistent, identifiable service names in logs and metrics (`caller`, `target_service`).
* W3C `traceparent` headers are ready to flow through dynamic discovery proxies.
* `InternalCommunicationMetrics` will immediately track circuit-breaker state transitions, fallbacks, and connection failures when client-side load balancing and resilient service discovery (Eureka / Consul / Kubernetes CoreDNS) are introduced in Module 06.
