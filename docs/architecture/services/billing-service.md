# Billing & Commercial Subscriptions Microservice

## 1. Overview

The **Billing Service** (`hyrrapp-billing-service`) operates autonomously on port **8083**. It is responsible for managing commercial pricing tiers, subscription lifecycles, payment provider webhook processing, and tenant entitlement validation.

---

## 2. Commercial Pricing Tiers

The service strictly enforces immutable commercial plan pricing:

| Tier | Price (INR) | Billing Cycle | Active Quotas & Entitlements |
|---|---|---|---|
| **Free** | **₹1** | Monthly | Standard job search, up to 5 job applications/month, basic profile |
| **Premium** | **₹5** | Monthly | Unlimited applications, featured applicant badge, salary insights |
| **Pro** | **₹15** | Monthly | All Premium features + direct recruiter messaging, AI interview prep |

---

## 3. Endpoints & API Contract

### Public Ingress (Routed via Edge Gateway)
* `GET /api/v1/billing/plans`: Returns available commercial plan pricing tiers.
* `POST /api/v1/billing/checkout`: Creates a subscription record for a company/user.
  - Headers: `X-Tenant-Id`
  - Body: `{"companyId": 505, "planName": "PRO"}`
* `GET /api/v1/billing/subscription?companyId={id}`: Retrieves active subscription status.
  - Security: Asserts caller `X-Tenant-Id == companyId`; returns HTTP `403 Forbidden` on mismatch.
* `POST /api/v1/billing/webhook/payment`: Ingests payment webhook notifications from payment gateways.
  - Security: Requires `X-Webhook-Signature` (HMAC-SHA256) and `X-Webhook-Timestamp`.
  - Idempotency: Deduplicates using `idempotencyKey`; replayed deliveries return the original record.

### Private Inter-Service (Direct or HMAC Signed)
* `GET /internal/billing/entitlements/{companyId}`: Internal query for feature gate validation.
  - Security: Requires valid HMAC-SHA256 signature (`X-Internal-Signature`, `X-Internal-Timestamp`).
