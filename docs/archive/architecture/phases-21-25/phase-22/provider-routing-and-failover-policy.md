# Module 22 — Provider Routing and Failover Policy

## 1. Multi-Provider Routing & Operational Truthfulness

`EmailDeliveryService` supports a primary `EmailDeliveryProviderAdapter` (`JakartaSmtpEmailProviderAdapter`) and an optional secondary `EmailDeliveryProviderAdapter` (`secondaryProviderAdapter` / `hyrrapp.email.secondary-provider-id`).

- **Truthful Single-Provider Reporting**: In the default repository configuration where only `JAKARTA_SMTP` (or `LOCAL_SANDBOX_CAPTURE` when `hyrrapp.email.enabled=false`) is configured and no secondary live provider credentials are provisioned, `EmailDeliveryService.getDeliveryOperationalHealth()` explicitly reports:
  - `"multiProviderFailoverStatus": "BLOCKED_SECONDARY_PROVIDER_NOT_CONFIGURED"`
  - `"secondaryProviderId": "NONE"`
- **Controlled Multi-Provider Verification**: When a secondary `EmailDeliveryProviderAdapter` is registered, `EmailDeliveryService` routes submissions to the primary provider first and fails over to the secondary provider **only** when deterministic safety criteria are satisfied.

---

## 2. Failover Eligibility Matrix

| Primary `EmailDeliveryErrorCode` | Primary `EmailSubmissionState` | `safelyFailoverEligible` | Failover Action | Rationale |
| :--- | :--- | :--- | :--- | :--- |
| `CONNECTION_TIMEOUT_BEFORE_SEND` | `RETRYABLE_FAILURE` | `true` | **Fail over to secondary** | Connection failed before SMTP `DATA` transmission; zero risk of duplicate send by primary. |
| `TEMPORARY_PROVIDER_OUTAGE` | `RETRYABLE_FAILURE` | `true` | **Fail over to secondary** | Primary returned transient 4xx (`450`/`451`/`452`) rejecting acceptance. |
| `PROVIDER_RATE_LIMITED` | `RETRYABLE_FAILURE` | `true` | **Fail over to secondary** | Primary throttled submission (`421`/`429`) before accepting message. |
| `NETWORK_TIMEOUT_AMBIGUOUS` | `UNKNOWN_OUTCOME` | `false` | **BLOCKED (Never fail over)** | Socket read timed out *after* message payload transmission began; primary may have accepted and queued the email. Blind failover would cause duplicate sends. |
| `INVALID_PROVIDER_CREDENTIALS` | `PERMANENT_FAILURE` | `false` | **BLOCKED (Never fail over)** | Configuration/authentication defect (`535`) requires operator remediation. |
| `TLS_VERIFICATION_FAILURE` | `PERMANENT_FAILURE` | `false` | **BLOCKED (Never fail over)** | Security/certificate validation error. |
| `PERMANENT_PROVIDER_REJECTION` | `PERMANENT_FAILURE` | `false` | **BLOCKED (Never fail over)** | Permanent 5xx rejection (`550`/`553`/`554`). |
| `INVALID_RECIPIENT` / `UNAUTHORIZED_SENDER` / `HEADER_INJECTION_DETECTED` | `REJECTED` | `false` | **BLOCKED (Rejected pre-send)** | Request failed validation gate before any provider contact. |
| `RECIPIENT_SUPPRESSED_*` | `SUPPRESSED` | `false` | **BLOCKED (Suppressed pre-send)** | Suppressed recipients must never bypass suppression via secondary provider failover. |

