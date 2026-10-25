# MODULE 21 — REMEDIATION BACKLOG

## HirrApp | Production-Grade Microservices Migration

**Module:** 21 — Consumer Inbox, Idempotency & Ordering  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  

---

## Backlog Items

| ID | Category | Description | Severity | Target Phase / Module | Remediation Plan |
|---|---|---|---|---|---|
| **REM-21-01** | Operations | Automated Scheduled Stale Lease Recovery Job | Low | Phase D (Module 22) | Schedule `@Scheduled(fixedDelay = 60000)` runner invoking `consumerInboxService.recoverStaleProcessingClaims(Duration.ofMinutes(5))`. |
| **REM-21-02** | Retention | Automated 30-Day Completed Inbox Record Purge Job | Low | Phase D (Module 22) | Implement nightly cron runner executing `consumerInboxService.purgeCompletedInboxRecords(30)`. |
| **REM-21-03** | Observability | Prometheus Alerting Rules for Sequence Gaps and DLQ Volume | Medium | Phase E (Module 24) | Define Grafana/Prometheus alert rules for `hyrrapp_inbox_ordering_violation_total` > 0 and `hyrrapp_inbox_dlq_total` > 5. |
| **REM-21-04** | Distributed Tracing | W3C traceparent context propagation from Kafka record headers to MDC | Medium | Phase E (Module 23) | Extract W3C `traceparent` byte headers in `ReliableKafkaConsumerAdapter` and populate `MDC.put("traceId", ...)`. |
