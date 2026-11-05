# Module 34: Notification Observability Metrics Catalog

## 1. Metric Naming Standards & Cardinality Rules

All notification, email delivery, consumer, and workflow metrics collected by `NotificationObservabilityMetrics` conform to:
1. **Naming Convention**: `hyrrapp.<domain>.<component>.<measure>_<unit>`
2. **Cardinality Boundary**: Tag values must belong strictly to finite enums or controlled static catalogs.
   - **Allowed Dimensions**: `channel`, `provider`, `type`, `priority`, `outcome`, `status`, `reason`, `error_type`, `trigger_type`, `status_class`.
   - **Strictly Forbidden Dimensions**: `user_id`, `recipient_email`, `notification_id`, `eventId`, `traceId`, `spanId`, `correlationId`, raw URLs, exception messages.

---

## 2. Notification Processing Metrics

| Metric Name | Type | Description | Allowed Tags |
|---|---|---|---|
| `hyrrapp.notifications.accepted.total` | Counter | Total notifications accepted into the delivery pipeline. | `type`, `channel`, `priority` |
| `hyrrapp.notifications.processed.total` | Counter | Total notifications successfully processed through delivery pipeline. | `channel`, `outcome` |
| `hyrrapp.notifications.processing.duration` | Timer | Latency distribution of notification processing pipeline. | `channel`, `outcome` |
| `hyrrapp.notifications.suppressed.total` | Counter | Total notifications dropped/suppressed by policies or entitlements. | `channel`, `reason` |
| `hyrrapp.notifications.duplicates.total` | Counter | Total duplicate notification events detected via idempotency keys. | `event_type` |
| `hyrrapp.notifications.retried.total` | Counter | Total delivery retry attempts across channels. | `channel` |

---

## 3. Email Delivery & Provider Metrics

| Metric Name | Type | Description | Allowed Tags |
|---|---|---|---|
| `hyrrapp.email.delivery.attempts.total` | Counter | Total dispatch attempts to external email providers. | `provider`, `outcome` |
| `hyrrapp.email.delivery.duration` | Timer | Latency distribution of external email provider requests. | `provider`, `outcome` |
| `hyrrapp.email.delivery.failures.total` | Counter | Total delivery failures reported by email providers. | `provider`, `error_type` |

---

## 4. Message Broker Consumer & Automation Metrics

| Metric Name | Type | Description | Allowed Tags |
|---|---|---|---|
| `hyrrapp.events.consumed.total` | Counter | Total domain events consumed from message broker. | `event_type`, `outcome` |
| `hyrrapp.events.processing.duration` | Timer | Duration of consumer message processing. | `event_type` |
| `hyrrapp.events.failures.total` | Counter | Total consumer processing errors and exceptions. | `event_type`, `error_type` |
| `hyrrapp.automation.executions.total` | Counter | Total notification automation rule executions. | `trigger_type`, `outcome` |
| `hyrrapp.automation.execution.duration` | Timer | Latency distribution of rule AST evaluation and action dispatch. | `trigger_type` |

---

## 5. Prometheus Actuator Endpoint & Scraping

- **Endpoint**: `GET /actuator/prometheus`
- **Port**: Inherited from management port (default: 8082)
- **Scrape Configuration**:
  ```yaml
  scrape_configs:
    - job_name: 'hyrrapp-notification-service'
      metrics_path: '/actuator/prometheus'
      scrape_interval: 15s
      static_configs:
        - targets: ['localhost:8082']
  ```

