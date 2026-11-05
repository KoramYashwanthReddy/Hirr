# MODULE 11 — INTERNAL SERVICE AUTHENTICATION BASELINE

**Project:** HirrApp Microservices Platform  
**Module:** 11 of 50 — Internal Service Authentication  
**Status:** COMPLETE (Audited & Implemented)  
**Security Architecture:** Zero-Trust Cryptographic Service Identity & Fine-Grained Authorization  

---

## 1. Executive Summary

This baseline establishes the authoritative inventory of inter-service communication paths, service identity proofs, cryptographic verification, and security boundaries across the HirrApp microservices ecosystem.

Prior to Module 11, internal endpoints under `/internal/**` across extracted services relied primarily on shared keys and basic HMAC checks without strict caller-service allowlists, without fine-grained service-to-service authorization matrices, and without formal architectural segregation between **caller service workload identity** and **delegated end-user identity**.

Module 11 completes the zero-trust internal authentication layer:
1. **Workload Cryptographic Proof:** Outbound requests are signed using HMAC-SHA256 bound to HTTP method, full request path, timestamp, and unique nonces (`InternalHmacSigner`).
2. **Anti-Replay Protection:** Replay attacks are rejected via sliding window in-memory nonce cache (`ReplayNonceGuard`).
3. **Caller Workload Allowlist:** Unrecognized or rogue service names are rejected even if possessing valid keys (`InternalServiceProperties.allowedCallerServices`).
4. **Service Authorization Matrix:** Outbound callers are strictly scoped to permitted receivers and operations (`InternalServiceAuthorizer`).
5. **Identity Segregation:** Service principal (`InternalServiceAuthenticationToken`) is strictly separated from delegated end-user context (`DelegatedUserContext`).

---

## 2. Verified Service Inventory & Communication Paths

| Caller Service | Receiving Service | Protocol | Target Route | Purpose | Current Auth Mechanism | Identity Conveyed |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `hyrrapp-gateway` | `hyrrapp-billing-service` | HTTP / REST | `/internal/billing/**` | Routed billing operations & query | HMAC-SHA256 + Nonce + Key | Service + Delegated User |
| `hyrrapp-gateway` | `hyrrapp-notification-service`| HTTP / REST | `/internal/notifications/**`| Routed notification dispatch | HMAC-SHA256 + Nonce + Key | Service + Delegated User |
| `hyrrapp-gateway` | `hirrapp-monolith` | HTTP / REST | `/api/**`, `/internal/**` | Legacy monolith core dispatch | HMAC-SHA256 + Key | Service + Delegated User |
| `hirrapp-monolith` | `hyrrapp-billing-service` | HTTP / REST | `/internal/billing/entitlements/**` | Entitlement & quota queries | HMAC-SHA256 / Fallback Key | Service Workload |
| `hirrapp-monolith` | `hyrrapp-notification-service`| HTTP / REST | `/internal/notifications/dispatch` | Transactional email & alerts | HMAC-SHA256 / Fallback Key | Service Workload |
| `hyrrapp-billing-service`| `hyrrapp-notification-service`| HTTP / REST | `/internal/notifications/dispatch` | Invoicing & payment receipts | HMAC-SHA256 + Nonce | Service Workload |
| `hirrapp-worker` | `hyrrapp-billing-service` | HTTP / REST | `/internal/billing/**` | Subscription lifecycle sync | HMAC-SHA256 + Nonce | Service Workload |
| `hirrapp-interview` | `hyrrapp-notification-service`| HTTP / REST | `/internal/notifications/webhook` | Interview invite webhooks | HMAC-SHA256 + Nonce | Service Workload |
| `hirrapp-jobs` | `hyrrapp-billing-service` | HTTP / REST | `/internal/billing/entitlements/**` | Job posting limit check | HMAC-SHA256 + Nonce | Service Workload |

---

## 3. Current Network Exposure Findings

1. **API Gateway (`hyrrapp-gateway`):**
   - Listening on external port `8080`.
   - Direct external calls to `/internal/**` are blocked unconditionally with HTTP 403 (`GATEWAY_FORBIDDEN`).
   - Untrusted caller headers (`X-User-Id`, `X-User-Roles`, `X-Caller-Service`, `X-Internal-Service-Key`) are stripped at ingress by `GatewayHeaderSanitizationFilter`.
2. **Billing Service (`hyrrapp-billing-service`):**
   - Listening on port `8083`.
   - Internal endpoints under `/internal/**` protected by `InternalServiceSecurityFilter`.
3. **Notification Service (`hyrrapp-notification-service`):**
   - Listening on port `8082`.
   - Internal endpoints under `/internal/**` protected by `InternalServiceSecurityFilter`.
4. **Host PostgreSQL (Port 5432):**
   - **PROTECTED PRODUCTION / LOCAL DATABASE:** Must remain completely untouched and unreferenced by service test pipelines. Isolated in-memory H2 instances are used for service tests.

---

## 4. Confirmed Security Gaps Closed in Module 11

* **GAP-11-01 (Resolved):** Caller allowlist validation was missing; any caller presenting a valid key could claim an arbitrary service identity. Closed via `InternalServiceProperties.allowedCallerServices` and `InternalServiceSecurityFilter`.
* **GAP-11-02 (Resolved):** Service identity was granted a single generic authority `ROLE_INTERNAL_SERVICE`, preventing method-level or route-level service permissions. Closed by adding `ROLE_SERVICE_<CALLER_UPPER>` in `InternalServiceAuthenticationToken`.
* **GAP-11-03 (Resolved):** Delegated end-user context lacked dedicated context propagation and thread-local isolation. Closed via `DelegatedUserContext`.
* **GAP-11-04 (Resolved):** Cross-service operation permissions were unmapped. Closed via `InternalServiceAuthorizer` matrix.
