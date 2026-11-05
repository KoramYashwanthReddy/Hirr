# HirrApp Notification & Email Microservices — Service Authentication Matrix

**Document Reference:** `docs/architecture/notification-service-authentication-matrix.md`  
**Module:** Module 06 — Service-to-Service Authentication, JWT Validation & Distributed Tenant Isolation  
**Status:** Approved & Implemented  
**Date:** October 31, 2026  
**Audience:** Platform Architects, Microservice Developers, Security Auditors  

---

## 1. Executive Summary

This document specifies the Service-to-Service (S2S) and User-to-Service (U2S) authentication matrix across all REST endpoints, WebSocket handlers, and SSE streaming channels exposed by `hyrrapp-notification-service` (Port 8085) and managed by `hyrrapp-gateway` (Port 8080).

---

## 2. Endpoint Authorization & Authentication Matrix

| Endpoint URI Pattern | HTTP Method | Authentication Scheme | Required Headers | Minimum Authority / Role | Purpose & Handling |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `/actuator/health` | GET | None (Permit All) | None | Anonymous | Liveness & Readiness probe for Kubernetes / Docker. |
| `/actuator/info`, `/metrics` | GET | None / Ops Auth | None | Anonymous / DevSecOps | Operational metrics and Prometheus scraping. |
| `/internal/notifications/send` | POST | S2S Service Secret | `X-Internal-Service-Key`, `X-Caller-Service` | `ROLE_INTERNAL_SERVICE` | Dispatches single notification from other microservices. |
| `/internal/notifications/batch` | POST | S2S Service Secret | `X-Internal-Service-Key`, `X-Caller-Service` | `ROLE_INTERNAL_SERVICE` | Dispatches batch recruitment alerts. |
| `/internal/notifications/events/**` | POST | S2S Service Secret | `X-Internal-Service-Key`, `X-Caller-Service` | `ROLE_INTERNAL_SERVICE` | Domain event ingestion from Kafka/RabbitMQ/Monolith. |
| `/internal/email/send` | POST | S2S Service Secret | `X-Internal-Service-Key`, `X-Caller-Service` | `ROLE_INTERNAL_SERVICE` | Transactional email transmission via SMTP/SendGrid. |
| `/api/v1/notifications` | GET | Bearer JWT / Sanitized Header | `Authorization: Bearer <jwt>` | `ROLE_USER` / Authenticated | Retrieves current authenticated user's notification list. |
| `/api/v1/notifications/{id}/read` | PUT | Bearer JWT / Sanitized Header | `Authorization: Bearer <jwt>` | `ROLE_USER` / Authenticated | Marks specific notification read (scoped by `userId`). |
| `/api/v1/notifications/{id}/unread`| PUT | Bearer JWT / Sanitized Header | `Authorization: Bearer <jwt>` | `ROLE_USER` / Authenticated | Marks specific notification unread (scoped by `userId`). |
| `/api/v1/notifications/read-all` | POST | Bearer JWT / Sanitized Header | `Authorization: Bearer <jwt>` | `ROLE_USER` / Authenticated | Marks all unread notifications read for authenticated user. |
| `/api/v1/notifications/unread-count`| GET | Bearer JWT / Sanitized Header | `Authorization: Bearer <jwt>` | `ROLE_USER` / Authenticated | Returns real-time badge count for authenticated user. |
| `/api/notifications/stream-ticket` | POST | Bearer JWT | `Authorization: Bearer <jwt>` | `ROLE_USER` / Authenticated | Issues single-use 60s ticket for SSE connection. |
| `/api/notifications/stream` | GET | SSE Ticket Exchange | Query Param `ticket=<uuid>` | Valid Ticket Principal | Server-Sent Events real-time event delivery stream. |
| `/api/notifications/push/vapid-public-key` | GET | Permit All | None | Anonymous | Retrieves Web Push public key for browser service worker. |
| `/api/notifications/push/subscribe` | POST | Bearer JWT | `Authorization: Bearer <jwt>` | `ROLE_USER` / Authenticated | Registers Web Push subscription for authenticated user. |
| `/api/notification-preferences` | GET, PUT | Bearer JWT | `Authorization: Bearer <jwt>` | `ROLE_USER` / Authenticated | Manages channel preferences and quiet hours for user. |
| `/api/admin/notification-policies/**` | ALL | Bearer JWT or S2S | `Authorization` or `X-Internal-Service-Key` | `ROLE_ADMIN`, `ROLE_SUPERADMIN`, `ROLE_COMPANY_ADMIN`, `ROLE_INTERNAL_SERVICE` | Global policy management and SLA rules. |
| `/api/admin/email-template-studio/**` | ALL | Bearer JWT or S2S | `Authorization` or `X-Internal-Service-Key` | `ROLE_ADMIN`, `ROLE_SUPERADMIN`, `ROLE_ADMIN_READONLY`, `ROLE_INTERNAL_SERVICE` | Template editing and preview studio. |
| `/ws/**` | STOMP | STOMP Connect Frame | `Authorization: Bearer <jwt>` in STOMP headers | `ROLE_USER` / Authenticated | Real-time WebSocket notification broker. |

---

## 3. Service Identity & Approved Caller Whitelist

To eliminate service impersonation across internal VPC networks, `InternalNotificationAuthFilter` enforces a dual-control check:
1. **Cryptographic / Secret Possession:** The caller must supply `X-Internal-Service-Key` matching `hyrrapp.services.internal-service-key` (configured via environment variable).
2. **Identity Whitelist (`APPROVED_CALLERS`):** The caller must declare its service name via `X-Caller-Service`, which must belong to the approved whitelist:

```java
private static final Set<String> APPROVED_CALLERS = Set.of(
    "identity", "identity-service", "hyrrapp-identity-service", "hirrapp-identity-service",
    "profile", "profile-service", "hyrrapp-profile-service",
    "jobs", "jobs-service", "hyrrapp-jobs-service",
    "company", "company-service", "hyrrapp-company-service",
    "application", "application-service", "hyrrapp-application-service",
    "billing", "billing-service", "hyrrapp-billing-service",
    "notification", "notification-service", "hyrrapp-notification-service",
    "gateway", "hyrrapp-gateway", "hirrapp-gateway",
    "monolith", "hyrrapp-monolith",
    "interview", "interview-service", "hyrrapp-interview-service", "hirrapp-interview",
    "social", "messaging", "recommendation"
);
```

### 3.1 Failure Responses
- **Missing or Invalid Key:**
  ```json
  {
    "success": false,
    "error": {
      "code": "UNAUTHORIZED_INTERNAL_CALL",
      "message": "Invalid or missing internal service key"
    }
  }
  ```
  Status: `HTTP 403 Forbidden`
- **Unapproved Caller Name:**
  ```json
  {
    "success": false,
    "error": {
      "code": "UNAUTHORIZED_CALLER_SERVICE",
      "message": "Caller service identity is not authorized"
    }
  }
  ```
  Status: `HTTP 403 Forbidden`

---

## 4. Gateway Downstream Propagation Rules

When a request arrives at `hyrrapp-gateway`:
1. `GatewayHeaderSanitizationFilter` strips client-supplied `X-User-Id`, `X-User-Email`, `X-User-Role`, `X-Company-Id`, and `X-Internal-Service-Key`.
2. `GatewayJwtValidator` validates the incoming user JWT token.
3. If valid, the gateway injects the verified claims as downstream headers:
   - `X-User-Id`: Extracted `sub` claim.
   - `X-User-Email`: Extracted `email` claim.
   - `X-User-Role`: Extracted `roles` claim.
   - `X-Company-Id`: Extracted `company_id` / `tenant_id` claim.
   - `X-Internal-Service-Key`: Gateway's configured internal service secret.
   - `X-Caller-Service`: `gateway`.
4. The downstream `NotificationJwtAuthenticationFilter` validates that the `X-Internal-Service-Key` is present and matches its expected key before trusting the `X-User-Id` / `X-Company-Id` headers.
5. If the request contains both a direct `Authorization: Bearer <jwt>` and internal headers, the direct JWT validation takes precedence, establishing a zero-trust fallback.

