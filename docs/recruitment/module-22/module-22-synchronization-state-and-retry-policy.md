# Module 22: Synchronization State Machine & Retry Policy

## 1. Executive Summary

Calendar synchronization between HirrApp and third-party calendar providers (Google Calendar, Microsoft Outlook) operates across unreliable public networks and third-party rate limits. An enterprise recruitment platform requires a resilient synchronization state machine, deterministic retry semantics with exponential backoff and jitter, and strict distinction between transient operational faults and terminal authorization failures.

Module 22 defines the synchronization lifecycle on `ExternalCalendarEvent` (`SYNCED`, `PENDING_RETRY`, `FAILED`, `CANCELLED`), an exponential backoff formula with jitter, and automatic terminal connection degradation (`EXPIRED`) upon OAuth 2.0 token revocation.

---

## 2. Synchronization State Machine

```
              ┌───────────────────────────┐
              │          SCHEDULED        │
              │   (Internal Interview)    │
              └─────────────┬─────────────┘
                            │ AFTER_COMMIT event
                            ▼
              ┌───────────────────────────┐
              │       OUTBOUND SYNC       │
              │  (Provider.createEvent)   │
              └───────┬───────────┬───────┘
          Success     │           │ Provider Failure (5xx / 429 / Timeout)
                      ▼           ▼
        ┌──────────────────┐ ┌───────────────────────┐
        │      SYNCED      │ │     PENDING_RETRY     │
        │ external_event_id│ │  retry_count < max    │
        │     etag set     │ │   next_retry_at set   │
        └─────────┬────────┘ └───────────┬───────────┘
                  │                      │ Exceeded Max Retries (5)
                  │ Reschedule/Cancel    ▼
                  │           ┌──────────────────────┐
                  │           │        FAILED        │
                  │           │ Requires Manual Sync │
                  │           └──────────────────────┘
                  ▼
        ┌──────────────────┐
        │  UPDATED / SYNCED│
        │ (or CANCELLED)   │
        └──────────────────┘
```

---

## 3. Error Classification & Strategy

| Provider Error Code | Classification | Retryable? | Immediate Action | Next State |
|:---|:---|:---:|:---|:---|
| **401 Unauthorized** | Terminal Auth Failure | **No** | Mark connection `EXPIRED`, notify user | `FAILED` |
| **403 Forbidden (Quota/Rate Limit)** | Transient Rate Limit | **Yes** | Exponential backoff with jitter | `PENDING_RETRY` |
| **403 Forbidden (Insufficient Perms)**| Terminal Auth Failure | **No** | Mark connection `EXPIRED`, notify user | `FAILED` |
| **404 Not Found** (on update/delete) | Resource Missing | **No** | Recreate event or log warning | `FAILED` / New Event |
| **409 Conflict** (ETag mismatch) | Concurrency Conflict | **Yes** | Re-fetch latest ETag and re-apply | `PENDING_RETRY` |
| **429 Too Many Requests** | Transient Rate Limit | **Yes** | Honor `Retry-After` header or backoff | `PENDING_RETRY` |
| **500 Internal Server Error** | Transient Provider Error| **Yes** | Exponential backoff | `PENDING_RETRY` |
| **502 / 503 / 504** | Transient Network/Gateway| **Yes** | Exponential backoff with jitter | `PENDING_RETRY` |
| **Connection Timeout** | Network Partition | **Yes** | Exponential backoff with jitter | `PENDING_RETRY` |

---

## 4. Exponential Backoff Formula with Jitter

To prevent synchronized retry storms ("thundering herd") against external APIs, retry delays incorporate randomized full jitter:

$$T_{\text{wait}} = \min(T_{\text{max}}, T_{\text{base}} \times 2^{\text{attempt}}) \times (0.75 + 0.5 \times \text{random}())$$

- **Base Delay ($T_{\text{base}}$)**: 5 seconds (5,000 ms)
- **Multiplier**: $2.0$
- **Max Delay ($T_{\text{max}}$)**: 900 seconds (15 minutes)
- **Max Retry Count**: 5 attempts
- **Jitter Range**: $0.75 \times$ to $1.25 \times$ calculated delay

### Implementation in `CalendarIntegrationServiceImpl`:
```java
long baseDelayMs = 5_000L;
long maxDelayMs = 900_000L;
long calculatedDelay = Math.min(maxDelayMs, (long) (baseDelayMs * Math.pow(2, retryCount)));
double jitter = 0.75 + (0.5 * Math.random());
long finalDelayMs = (long) (calculatedDelay * jitter);
event.setNextRetryAt(Instant.now().plusMillis(finalDelayMs));
```

---

## 5. Token Revocation & Terminal Connection Degradation

When an external provider returns HTTP 401 or HTTP 403 (with `invalid_grant` or revoked permissions), continuing to retry the sync request is useless and risks getting the application IP blocked.

1. **Connection Transition**: The `CalendarConnection` state transitions from `CONNECTED` to `EXPIRED`.
2. **Sync Suspension**: All pending outbound events for this connection are marked `FAILED` with error message `"OAuth token expired or revoked by provider"`.
3. **Notification**: The recruiter is prompted in the UI with a reconnect pill to re-authorize the OAuth 2.0 grant.

