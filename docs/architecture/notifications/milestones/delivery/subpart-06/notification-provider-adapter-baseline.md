# Module 44 — Email Provider Adapter Framework Baseline Audit

## 1. Executive Summary & Inventory

This baseline report audits the email integration layer of the HirrApp Notification & Email microservices architecture (`services/hyrrapp-notification-service`) prior to implementing Module 44. The system currently possesses strong foundations established in Module 21 (Jakarta Mail / SMTP Delivery) and Module 22 (Multi-Provider Failover & Suppression Management), but lacks a formal provider registry, standardized capability negotiation, external API connector abstraction (such as SendGrid), and administrative provider lifecycle operations.

---

## 2. Existing Provider Inventory

| Field | Jakarta Mail / SMTP | SendGrid (Targeted) | Local Sandbox Capture |
| :--- | :--- | :--- | :--- |
| **Provider ID** | `JAKARTA_SMTP` | `SENDGRID` | `LOCAL_SANDBOX_CAPTURE` |
| **Integration Type** | SMTP / TLS (Jakarta Mail) | HTTP REST API (v3 Mail Send) | In-Memory / Simulated |
| **Implementation Class** | `JakartaSmtpEmailProviderAdapter` | To be created in Module 44 | Embedded in `JakartaSmtpEmailProviderAdapter` |
| **Configuration Source** | `NotificationEmailProperties` | `NotificationEmailProperties` | Automatic fallback (`enabled=false`) |
| **Authentication** | Username / Password via Spring Mail | API Key (`Bearer SG...`) | None (Local) |
| **Capabilities** | HTML, Plain Text, Custom Headers | HTML, Plain Text, Custom Headers, Webhooks, Message IDs | Full simulation |
| **Timeout Settings** | `connectionTimeoutMs`, `readTimeoutMs` | HTTP connect & read timeouts | N/A |
| **Error Handling** | `EmailDeliveryErrorCode` mapping | HTTP status code normalization | Returns `NONE` |
| **Retry Behavior** | Safely retryable on connection timeouts & 4xx | Retryable on 429 (rate limit) & 5xx outages | None needed |
| **Idempotency** | Local DB reservation (`idempotency_key`) | Client-supplied custom args / headers | Local DB reservation |
| **Webhooks** | Inbound bounce/complaint webhooks (M22) | SendGrid Event Webhook format (M22) | N/A |
| **Operational Status** | Verified in Module 21/22 tests | Planned in Module 44 | Verified in Module 21/22 tests |
| **Recommended Action** | Standardize & enrich capabilities | Implement complete adapter & client | Formalize as standalone adapter |

---

## 3. End-to-End Delivery Flow

The email delivery lifecycle follows an authoritative 5-step sequence in `EmailDeliveryService`:

```
1. Notification Domain / Workflow requests email
                      │
                      ▼
2. Validation & Recipient Authorization
   - Format validation, header injection check, sender authorization
                      │
                      ▼
3. Suppression Evaluation (Pre-Send Gate)
   - Checks Hard Bounces, Spam Complaints, Soft Bounce Threshold, Consent
                      │
                      ▼
4. Step 1: Database Reservation (Short DB Transaction)
   - Idempotency deduplication check; sets SUBMISSION_IN_PROGRESS
                      │
                      ▼
5. Step 2: Provider Invocation (OUTSIDE DB Transaction)
   - Selects primary provider (Jakarta SMTP, SendGrid, etc.)
   - If failover-eligible error occurs, attempts configured secondary provider
                      │
                      ▼
6. Step 3: Database Finalization (Short DB Transaction)
   - Persists provider message ID, latency, and observed state (ACCEPTED, RETRYABLE_FAILURE, etc.)
```

---

## 4. Architectural Gaps Identified

1. **Tight Coupling to Injected Adapter**: `EmailDeliveryService` directly injects a single `EmailDeliveryProviderAdapter providerAdapter`, requiring manual test overrides or volatile field mutations for secondary providers.
2. **Missing Provider Registry**: No central component dynamically discovers, enumerates, or validates available provider adapters or their unique IDs.
3. **Implicit Capabilities**: Adapters do not explicitly declare their supported feature set (e.g., attachments, webhook receipts, idempotency), leading to runtime ambiguity.
4. **Absence of SendGrid HTTP Adapter**: SendGrid integration was previously simulated or deferred; no concrete HTTP API adapter exists in the codebase.
5. **Missing Administrative Lifecycle Controls**: Operators have no REST endpoints or audit trails to inspect provider health, run diagnostics, or dynamically enable/disable connectors without redeploying.
6. **Feature Flag Disconnect**: Module 43 operational kill switches (`notification.channel.email.enabled`) need first-class integration into provider selection and routing.

---

## 5. Reuse and Modernization Strategy

* Preserve `EmailDeliveryProviderAdapter`, `EmailDeliveryRequest`, `EmailDeliveryResult`, `EmailDeliveryErrorCode`, and `EmailSubmissionState` without breaking existing test signatures.
* Extend the framework with `EmailProviderCapabilities`, `EmailProviderRegistry`, and `EmailProviderRouter`.
* Implement a robust `SendGridEmailProviderAdapter` with pluggable HTTP transport.
* Introduce an administrative controller (`AdminEmailProviderController`) secured with Spring Security RBAC.

