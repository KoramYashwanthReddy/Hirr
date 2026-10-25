# PHASE G — FAILURE DIAGNOSTICS & ROOT-CAUSE TRIAGE

## 1. Diagnostic Architecture

When production incidents occur, engineers need to answer six critical questions without leaking secrets or examining production database tables:
1. **Which request failed?** -> Isolated by `X-Correlation-ID` and `X-Request-ID`.
2. **Which service handled it?** -> Isolated by `serviceName` in MDC and headers.
3. **How did the request propagate?** -> Followed across boundaries via W3C `traceparent` (traceId & spanId).
4. **Which downstream dependency failed?** -> Recorded by `InternalCommunicationMetrics` (`target_service`, `failure_type`).
5. **How long did each phase take?** -> Measured by `durationMs` and Micrometer Timers.
6. **Was it a database, security, or business error?** -> Classifiable without leaking raw SQL or credentials.

---

## 2. Common Failure Diagnostic Scenarios

### Scenario 1: Downstream Service Timeout or Connection Refused
* **Symptoms:** Public client receives HTTP 504 Gateway Timeout or HTTP 502 Bad Gateway.
* **Diagnostic Path:**
  1. Extract `X-Correlation-ID` from client error envelope.
  2. Grep Gateway logs for `X-Correlation-ID`:
     ```log
     2026-10-23T20:31:22.408 ERROR [hyrrapp-gateway] [corr=c74f... trace=d897...] c.h.gateway.GatewayForwardingService : Gateway forward failed with connectivity failure for target billing on subPath /api/v1/billing/plans: Connection refused: getsockopt
     ```
  3. Metric confirmation:
     `hyrrapp_internal_requests_timeouts_total{caller="hyrrapp-gateway", target_service="billing"}` increments.
  4. Root Cause: `hyrrapp-billing-service` instance was offline or container failed.

### Scenario 2: Database Connection Pool Exhaustion
* **Symptoms:** Latency spikes across all endpoints; HTTP 500 errors returned with message `"A database operation failed while processing the request"`.
* **Diagnostic Path:**
  1. Inspect Actuator metrics:
     `curl http://localhost:8080/actuator/metrics/hikaricp.connections.pending`
  2. If pending > 0 and idle == 0:
     Connection pool is saturated.
  3. Check log statement:
     ```log
     2026-10-23T20:36:44 WARN [hyrrapp-core] [corr=bc4c...] Connection acquisition timed out after 30000ms.
     ```
  4. Redaction check: The logged error is scrubbed by `SensitiveDataRedactor.sanitizeExceptionMessage`—no database passwords or port numbers appear.

### Scenario 3: Stalled Outbox or High Dead-Letter Quarantine
* **Symptoms:** Users complete checkout or apply for jobs, but emails or webhook notifications are never delivered.
* **Diagnostic Path:**
  1. Check Prometheus gauge:
     `hyrrapp_outbox_oldest_event_age_seconds` > 300s.
  2. Check quarantine metric:
     `hyrrapp_outbox_quarantine_total{event_type="application.submitted"}`.
  3. Query outbox log records:
     ```log
     2026-10-23T20:30:53 WARN [hyrrapp-core] Event evt_9829 exceeded max delivery attempts (5). Moved to QUARANTINE.
     ```
  4. Root Cause: Downstream notification service rejected payload due to contract version mismatch.

### Scenario 4: Replay Attack or Nonce Expiration
* **Symptoms:** Internal service returns HTTP 403 Forbidden to another service.
* **Diagnostic Path:**
  1. Inspect service logs for `ReplayNonceGuard`:
     ```log
     2026-10-23T20:31:41.578 WARN [hyrrapp-billing] Replay attack detected! Duplicate nonce 'b8590796-a9d3-4ee5-ae00-05675aa4c842' from caller 'hyrrapp-gateway'
     ```
  2. Or clock skew alert:
     ```log
     2026-10-23T20:31:41.580 WARN [hyrrapp-billing] Nonce rejected due to timestamp outside allowed window: caller=hyrrapp-gateway, skew=400003ms
     ```
  3. Root Cause: NTP synchronization drift between server nodes (> 5 minutes skew).

---

## 3. Safe Log Analysis Cheatsheet

| Purpose | Command |
|---|---|
| Trace a single request across all logs | `grep "corr=bc4c59d1-a0d0" /var/log/hyrrapp/*.log` |
| Trace distributed W3C span hops | `grep "trace=d773f97f9c24" /var/log/hyrrapp/*.log` |
| Find all internal service timeouts | `grep "requests.timeouts" /var/log/hyrrapp/*.log` |
| Verify zero password leaks in logs | `grep -Ei "password=[^\[]" /var/log/hyrrapp/*.log` (Must return 0 results) |
| Inspect outbox queue backlog | `curl -s http://localhost:8080/actuator/prometheus \| grep hyrrapp_outbox` |
