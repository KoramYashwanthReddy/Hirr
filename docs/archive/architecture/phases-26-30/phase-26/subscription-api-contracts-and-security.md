# Module 26 — Subscription API Contracts and Security

## 1. API Contract Overview
The subscription API exposes endpoints under `/api/v1/billing` for clients and `/internal/billing` for inter-service communication.

### Client-Facing Endpoints
All tenant-facing endpoints require tenant authorization. If the authenticated caller's tenant ID differs from the target company ID, the endpoint responds with `403 FORBIDDEN`.

| HTTP Verb | Path | Request Body | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/billing/plans` | *None* | Lists available plans and pricing invariants. |
| `GET` | `/api/v1/billing/subscription` | `companyId` (query) | Returns active subscription summary DTO. |
| `GET` | `/api/v1/billing/subscriptions/lifecycle/current` | `companyId` (query) | Canonical lifecycle summary alias. |
| `GET` | `/api/v1/billing/subscription/history` | `companyId` (query) | Returns chronological state audit history. |
| `GET` | `/api/v1/billing/subscriptions/lifecycle/history` | `companyId` (query) | Canonical history alias. |
| `POST` | `/api/v1/billing/checkout` | `CheckoutRequest` | Initiates checkout session and subscription. |
| `POST` | `/api/v1/billing/subscription/cancel` | `CancelSubscriptionRequest` | Submits cancellation (immediate or end-of-period). |
| `POST` | `/api/v1/billing/subscriptions/lifecycle/cancel` | `CancelSubscriptionRequest` | Canonical cancel alias. |
| `POST` | `/api/v1/billing/subscription/cancel-reverse` | `ReverseCancellationRequest` | Reverses scheduled cancellation back to ACTIVE. |
| `POST` | `/api/v1/billing/subscriptions/lifecycle/cancel/reverse` | `ReverseCancellationRequest` | Canonical reverse cancel alias. |
| `POST` | `/api/v1/billing/subscriptions/lifecycle/resume` | `companyId` (query) | Resumes suspended/cancel_scheduled subscription. |
| `POST` | `/api/v1/billing/subscription/change-plan` | `ChangePlanRequest` | Upgrades/downgrades plan tier. |
| `POST` | `/api/v1/billing/webhook/payment` | `PaymentWebhookRequest` | Webhook receiver with HMAC and idempotency. |

### Internal Service RPC Endpoints
Protected by `InternalServiceSecurityFilter` using cryptographic HMAC signatures.

| HTTP Verb | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/internal/billing/entitlements/{companyId}` | Resolves current plan limits and feature flags. |
| `GET` | `/internal/billing/subscriptions/{companyId}/status` | Inter-service subscription status query. |
| `POST` | `/internal/billing/subscriptions/expire-due` | Triggers expiration sweep for overdue records. |

## 2. Multi-Tenant Security & Isolation
- **Tenant Context Resolution:** `InternalTenantContext.getCompanyId()` resolves the company identity from JWT or gateway headers.
- **Cross-Tenant Guard:**
  ```java
  private boolean isForbiddenCrossTenant(Long targetCompanyId) {
      Long callerTenant = InternalTenantContext.getCompanyId();
      return callerTenant != null && !callerTenant.equals(targetCompanyId);
  }
  ```
- **Replay & Tampering Guard on Webhooks:**
  Validates `X-Webhook-Signature` using SHA-256 HMAC over `idempotencyKey:transactionId:amountInr` with tolerance verification for timestamp skew.

