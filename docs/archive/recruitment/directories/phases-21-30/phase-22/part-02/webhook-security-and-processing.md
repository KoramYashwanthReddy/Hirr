# Module 22: Webhook Security, Ingestion & Processing

## 1. Executive Summary

External calendar providers (Google Calendar, Microsoft Outlook / Graph) issue asynchronous HTTP push notifications (webhooks) when calendar resources are modified externally. In an enterprise recruitment platform, ingesting webhook traffic presents distinct security, reliability, and concurrency challenges:
1. **Unauthenticated Public Endpoints**: Webhooks arrive from external servers without application user session cookies or Bearer JWTs.
2. **Replay & Spoofing Risks**: Attackers can attempt to forge event payloads or replay valid delivery payloads.
3. **Echo / Feedback Loops**: Inbound updates triggered by our own outbound sync operations can cause cyclic ping-pong sync storms if not suppressed.
4. **Denial of Service**: Unbounded payloads or slow consumers can exhaust memory or database connections.

Module 22 implements `CalendarWebhookSecurityService` and `CalendarWebhookController` with durable ledger recording (`calendar_webhook_deliveries`), cryptographic verification, strict payload bounding, replay protection, and loop detection.

---

## 2. Ingestion Flow Architecture

```
External Calendar Provider (Google / Microsoft)
                     │
                     │ HTTP POST (Headers + JSON Payload)
                     ▼
         CalendarWebhookController
                     │
    1. Enforce Max Payload Size (≤ 1 MB)
    2. Microsoft Handshake Check (validationToken -> echo 200)
    3. Verify Provider Authenticity (Google Token / MS clientState / HMAC)
                     │
                     ▼
       CalendarWebhookSecurityService
                     │
    4. Durable Ledger Ingestion (calendar_webhook_deliveries)
       - Check (provider, delivery_id) duplicate
       - If duplicate: return DUPLICATE (200 OK fast-ack)
       - Insert delivery record status = RECEIVED
                     │
    5. Echo Loop & Delta Detection
       - Check updated_at vs last outbound sync window (10s)
       - Check resource ETag against external_calendar_events.etag
       - If echo loop: mark PROCESSED, suppress sync
                     │
    6. Asynchronous Reconciliation Trigger
       - Enqueue delta sync for affected connection
       - Return 200 OK / 202 Accepted
```

---

## 3. Webhook Authentication & Signature Verification

### 3.1 Google Calendar Push Notifications
- **Protocol**: Google Calendar API sends HTTP POST notifications to the configured watch URI.
- **Verification Header**: `X-Goog-Channel-Token` carries the secret channel token supplied when the watch channel was opened (`CalendarProperties.WebhookProperties.google.webhookToken`).
- **Additional Metadata Headers**:
  - `X-Goog-Channel-ID`: Matches the unique subscription ID.
  - `X-Goog-Resource-State`: Notification state (`sync`, `exists`, `not_exists`).
  - `X-Goog-Message-Number`: Monotonically increasing delivery sequence ID.
- **Security Check**:
  ```java
  if (!expectedToken.equals(channelToken)) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid Google webhook channel token");
  }
  ```

### 3.2 Microsoft Graph Webhooks
- **Protocol**: Microsoft Graph change notifications.
- **Subscription Lifecycle Validation Handshake**:
  During subscription creation, Microsoft sends a validation request with `?validationToken={token}` query parameter. HirrApp responds immediately with `200 OK` and `text/plain` containing the exact `validationToken`.
- **Inbound Notification Verification**:
  Every change notification payload includes a `clientState` property inside each notification object. HirrApp asserts that `clientState` equals the configured secret `CalendarProperties.WebhookProperties.microsoft.clientState`.

### 3.3 Generic / HMAC-SHA256 Verification
- For providers transmitting signed request payloads, HirrApp verifies the `X-Hub-Signature-256` or `X-Signature` header using HMAC-SHA256 with the tenant's webhook signing secret. Constant-time comparison (`MessageDigest.isEqual`) prevents timing attacks.

---

## 4. Replay Attack Prevention & Durable Ledger

### 4.1 Schema: `calendar_webhook_deliveries`
Each delivery is assigned or extracted a unique delivery identifier:
- Google: `X-Goog-Channel-ID` + `:` + `X-Goog-Message-Number`
- Microsoft: Notification `id` or `subscriptionId` + timestamp
- Generic: Extracted delivery header or SHA-256 of payload

```sql
CREATE TABLE IF NOT EXISTS calendar_webhook_deliveries (
    id BIGSERIAL PRIMARY KEY,
    provider VARCHAR(64) NOT NULL,
    delivery_id VARCHAR(255) NOT NULL,
    resource_id VARCHAR(255),
    event_type VARCHAR(64),
    payload_hash VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'RECEIVED',
    error_message TEXT,
    received_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uk_calendar_webhook_provider_delivery UNIQUE (provider, delivery_id)
);
```

### 4.2 Idempotent Deduplication
When a duplicate delivery arrives (due to provider retries or network retransmits), the `CalendarWebhookSecurityService` detects the existing `(provider, delivery_id)` in the ledger, logs the duplicate reception, and returns HTTP 200 OK immediately without re-triggering business reconciliation.

---

## 5. Echo Loop & Cyclic Ping-Pong Suppression

When HirrApp updates an interview event in Google Calendar, Google triggers a push notification indicating the event was modified. Without loop suppression, HirrApp would interpret this as an external candidate/interviewer modification and process an internal update, which in turn triggers another sync, creating an infinite echo loop.

### Suppression Strategy:
1. **ETag Comparison**: External calendar events maintain an `etag` column. If the webhook payload contains the same ETag that HirrApp stored during its last outbound sync write, the change is known to originate from HirrApp and is skipped.
2. **Outbound Time-Window Suppression**: `ExternalCalendarEvent` tracks `last_synced_at`. If an inbound notification for that event arrives within a configurable grace window (e.g., 10 seconds) of our last write and matches our expected version, the event is marked `ECHO_SUPPRESSED` in the ledger and downstream handlers are bypassed.

---

## 6. Denial of Service & Payload Protection

1. **Max Payload Bounding**: Inbound HTTP bodies exceeding 1,048,576 bytes (1 MB) are rejected immediately at the controller layer with `413 Payload Too Large`.
2. **Strict Timeouts**: Webhook processing completes synchronous verification and delivery acknowledgment in `< 200ms`, delegating deep entity synchronization to asynchronous worker threads or transactional event queues.
3. **Database Guardrails**: Webhook payloads are hashed with SHA-256 for auditing rather than storing large raw JSON blobs in the primary database indefinitely.

