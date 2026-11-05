# SERVICE-TO-SERVICE AUTHORIZATION MATRIX

**Document Version:** 1.0.0  
**Effective Date:** 2026-10-24  
**Evaluator Implementation:** [`InternalServiceAuthorizer.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalServiceAuthorizer.java)  

---

## 1. Matrix Overview

The Service-to-Service Authorization Matrix specifies which authenticated internal callers are authorized to access specific downstream endpoints, HTTP verbs, and operational paths.

Access is denied by default. An internal call is rejected with HTTP 403 unless an explicit rule matches the caller identity, receiver service, HTTP method, and path pattern.

---

## 2. Caller-to-Receiver Permission Rules

| Caller Identity | Receiver Service | Method | Path Pattern | Purpose & Rationale | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `hyrrapp-gateway` | `*` (Any downstream) | `*` | `/internal/**` | Ingress gateway routing to downstream internal endpoints | ALLOWED |
| `hirrapp-gateway` | `*` (Any downstream) | `*` | `/internal/**` | Ingress gateway routing to downstream internal endpoints | ALLOWED |
| `hirrapp-monolith` | `hyrrapp-billing-service` | `GET` | `/internal/billing/entitlements/**` | Monolith checks active tenant plan, job posting limits, featured flags | ALLOWED |
| `hirrapp-monolith` | `hyrrapp-notification-service` | `POST` | `/internal/notifications/dispatch` | Monolith dispatches candidate & recruiter notifications | ALLOWED |
| `hirrapp-monolith` | `hyrrapp-notification-service` | `POST` | `/internal/notifications/webhook` | Monolith dispatches external webhook notifications | ALLOWED |
| `hirrapp-core` | `hyrrapp-billing-service` | `GET` | `/internal/billing/entitlements/**` | Monolith core checks tenant subscription entitlements | ALLOWED |
| `hirrapp-core` | `hyrrapp-notification-service` | `POST` | `/internal/notifications/dispatch` | Monolith core dispatches email/SMS/in-app notifications | ALLOWED |
| `hyrrapp-billing-service` | `hyrrapp-notification-service` | `POST` | `/internal/notifications/dispatch` | Billing dispatches invoice notifications and payment receipts | ALLOWED |
| `hyrrapp-billing-service` | `hyrrapp-notification-service` | `POST` | `/internal/notifications/webhook` | Billing dispatches payment gateway lifecycle webhooks | ALLOWED |
| `hirrapp-billing` | `hyrrapp-notification-service` | `POST` | `/internal/notifications/dispatch` | Billing dispatches invoice receipts | ALLOWED |
| `hirrapp-worker` | `*` (Any downstream) | `POST` | `/internal/**` | Background worker triggering scheduled reconciliation batch tasks | ALLOWED |
| `hyrrapp-worker` | `*` (Any downstream) | `POST` | `/internal/**` | Background worker triggering scheduled reconciliation batch tasks | ALLOWED |
| `hirrapp-jobs` | `hyrrapp-billing-service` | `GET` | `/internal/billing/entitlements/**` | Job module verifies quota before publishing job posting | ALLOWED |
| `hyrrapp-jobs` | `hyrrapp-billing-service` | `GET` | `/internal/billing/entitlements/**` | Job module verifies quota before publishing job posting | ALLOWED |
| `hirrapp-interview` | `hyrrapp-notification-service` | `POST` | `/internal/notifications/**` | Interview module dispatches interview invitation alerts & webhooks | ALLOWED |
| `hyrrapp-interview` | `hyrrapp-notification-service` | `POST` | `/internal/notifications/**` | Interview module dispatches interview invitation alerts & webhooks | ALLOWED |

---

## 3. Explicitly Denied & Restricted Operations

| Caller Identity | Target Path | Attempted Action | Enforcement | Reason |
| :--- | :--- | :--- | :--- | :--- |
| `hirrapp-jobs` | `/internal/billing/admin/**` | Admin reset / mutation | **DENIED (HTTP 403)** | Principle of Least Privilege: Jobs service only needs read-only entitlement checks. |
| `hirrapp-jobs` | `/internal/billing/subscriptions/all` | Bulk subscription delete | **DENIED (HTTP 403)** | Unauthorized destructive operation. |
| `hyrrapp-notification-service` | `/internal/billing/**` | Query billing data | **DENIED (HTTP 403)** | Notifications service has no business dependency on billing data. |
| `unknown-caller` | `/internal/**` | Any operation | **DENIED (HTTP 403)** | Unregistered caller identity. |
| Any caller | `/internal/**` | Missing credentials | **DENIED (HTTP 403)** | Unauthenticated request. |
