# Module 29 — Observability, Metrics, and Alerting

## 1. Executive Summary

Payment and subscription infrastructure requires high-fidelity observability to ensure early detection of payment gateway outages, signature misconfigurations, elevated webhook failure rates, and background reconciliation drift. Module 29 integrates structured SLF4J logging, correlation ID tracing, Micrometer metrics, and alerting thresholds.

---

## 2. Structured Logging & Correlation IDs

Every incoming webhook, reconciliation pass, and outbox emission is tagged with an end-to-end trace correlation ID (`correlationId`).
- For webhook requests, correlation ID is extracted from `X-Correlation-Id` or synthesized as `wh-<uuid>`.
- For background reconciliation, correlation ID is generated as `rec-sweep-<timestamp>`.
- In all log entries, company IDs, subscription IDs, and failure reasons are explicitly labeled for Elasticsearch/Prometheus indexing.

### 2.1 Sample Structured Log Output

```json
{
  "timestamp": "2026-10-31T16:20:00.125Z",
  "level": "INFO",
  "logger": "com.hyrrapp.modules.billing.webhook.WebhookEventProcessingServiceImpl",
  "message": "Subscription 55 successfully renewed until 2026-11-30T16:20:00. Payment: pay_123456",
  "companyId": 1001,
  "subscriptionId": 55,
  "correlationId": "wh-4f81-a9c2",
  "eventType": "subscription.charged",
  "traceId": "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01"
}
```

---

## 3. Micrometer Metrics Catalog

Module 29 exposes the following Prometheus-compatible metrics:

| Metric Name | Type | Description | Tags / Dimensions |
|---|---|---|---|
| `billing.webhook.ingested.total` | Counter | Total incoming webhook requests | `provider`, `status` (`ACCEPTED`, `REJECTED`, `DUPLICATE`) |
| `billing.webhook.processed.total` | Counter | Total webhooks processed | `provider`, `event_type`, `outcome` (`PROCESSED`, `FAILED`, `DEAD_LETTERED`) |
| `billing.webhook.duration.seconds` | Timer | Latency distribution of webhook processing | `provider`, `event_type` |
| `billing.reconciliation.drift.total` | Counter | Discrepancies detected during reconciliation | `discrepancy_type`, `healing_action` |
| `billing.reconciliation.duration.seconds`| Timer | Duration of global reconciliation sweeps | `run_type` (`global`, `targeted`) |
| `billing.subscription.transitions.total` | Counter | Subscription state changes executed | `transition_type` (`RENEWAL`, `UPGRADE`, `DOWNGRADE`, `CANCELLATION`, `EXPIRY`) |

---

## 4. Operational Alerting Thresholds

| Alert Name | Severity | Condition | Action / Runbook |
|---|---|---|---|
| **HighWebhookRejectionRate** | CRITICAL | `rate(billing.webhook.ingested{status="REJECTED"}[5m]) > 5%` | Verify webhook secret validity at Razorpay and HirrApp settings. |
| **DeadLetterQueueSpike** | HIGH | `increase(billing.webhook.processed{outcome="DEAD_LETTERED"}[15m]) >= 5` | SRE investigates worker errors and database connection health. |
| **HighReconciliationDrift** | WARNING | `increase(billing.reconciliation.drift.total[1h]) > 20` | Check if gateway webhook delivery is failing or delayed. |
| **DisputeOpenedAlert** | MEDIUM | `billing.webhook.processed{event_type="dispute.created"} > 0` | Notify Finance/Billing operations to submit evidence. |
| **CrossTenantMismatchQuarantine** | CRITICAL | `billing.webhook.processed{failure_category="CROSS_TENANT_MISMATCH"} > 0` | Security incident triage for possible tampering attempt. |

