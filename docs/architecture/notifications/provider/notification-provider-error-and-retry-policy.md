# Email Provider Error Normalization, Timeout & Retry Policy

## 1. Normalized Error Taxonomy

All transport and provider-specific exceptions are translated into standardized error codes in `com.hyrrapp.notification.delivery.EmailDeliveryErrorCode`:

| Error Code | Classification | Safely Retryable | Failover Eligible | Description |
| :--- | :--- | :--- | :--- | :--- |
| `NONE` | Success | No | No | Accepted or confirmed delivery |
| `INVALID_PROVIDER_CREDENTIALS` | Auth Failure | No | No | 401/403 or SMTP Auth Exception |
| `PROVIDER_RATE_LIMITED` | Rate Limited | Yes | Yes | 429 Too Many Requests (with `Retry-After`) |
| `TEMPORARY_PROVIDER_OUTAGE` | Outage | Yes | Yes | 5xx Server Error or temporary MTA deferral |
| `CONNECTION_TIMEOUT_BEFORE_SEND`| Network Timeout| Yes | Yes | Pre-send TCP handshake timeout |
| `NETWORK_TIMEOUT_AMBIGUOUS` | Read Timeout | No | No | Socket read timeout after message transmission |
| `PERMANENT_PROVIDER_REJECTION` | Rejection | No | No | 400 Bad Request, 550 Mailbox Unavailable |
| `TLS_CONFIGURATION_UNSAFE` | TLS Policy | No | No | Attempted non-TLS dispatch in production |

---

## 2. Handling Uncertain Submission Outcomes (`UNKNOWN_OUTCOME`)

When a socket read timeout occurs after the payload has been transmitted (`NETWORK_TIMEOUT_AMBIGUOUS`):
1. The provider submission outcome is inherently uncertain; the external provider may have accepted the message before the network connection dropped.
2. Immediate blind resubmission or automatic failover is **strictly blocked** to prevent duplicate email delivery to the end user.
3. The delivery record is marked `UNKNOWN_OUTCOME` (`safelyRetryable = false`).
4. Eventual reconciliation occurs through downstream webhook delivery receipt matching or manual operator triage.

---

## 3. Bounded Retry Management

* Bounded attempts: Up to `emailProperties.getMaxRetries()` (default: 3).
* Exponential backoff with jitter: Base delay 30s, max delay 900s.
* Dedicated background retry workers inspect only `RETRYABLE_FAILURE` states.
* Bypasses: Retries never bypass recipient suppression, unsubscribes, or consent withdrawals.

