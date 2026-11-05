# HirrApp Notification & Email Microservices — Inter-Service Connectivity Matrix

**Document Reference:** `docs/architecture/notification-inter-service-connectivity-matrix.md`  
**Module:** Module 08 — Service Discovery, Inter-Service Connectivity & Health Management  
**Status:** Approved & Implemented  
**Date:** October 31, 2026  
**Audience:** Platform Architects, Backend Engineers, DevOps Engineers  

---

## 1. Overview

This matrix catalogs all synchronous and asynchronous communication paths connecting to or originating from `hyrrapp-notification-service`.

---

## 2. Ingress & Egress Communication Matrix

| Source Service | Target Service | Path / Endpoint | Protocol / Transport | Auth Mechanism | Connect Timeout | Read Timeout | Failure Behavior | Verification Test |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `hyrrapp-gateway` | `hyrrapp-notification-service` | `/api/v1/notifications/**` | HTTP/1.1 REST | Bearer JWT | 3000ms | 5000ms | 503 Service Unavailable / Circuit Breaker OPEN | `GatewayJwtValidationAndHeaderSanitizationTest` |
| `hyrrapp-gateway` | `hyrrapp-notification-service` | `/api/notifications/stream` | HTTP SSE | Single-use UUID Ticket | 3000ms | 120000ms | Disconnect / Reconnect with fresh ticket | `Module25RealtimeNotificationSseAndBrowserPushTest` |
| `hyrrapp-monolith` | `hyrrapp-notification-service` | `/internal/notifications/send` | HTTP/1.1 REST | `X-Internal-Service-Key` + `X-Caller-Service` | 3000ms | 5000ms | Retries up to 3 times on 503; throws `InternalServiceException` | `Module08ServiceRoutingAndHealthCheckTest` |
| `hyrrapp-billing` | `hyrrapp-notification-service` | `/internal/notifications/send` | HTTP/1.1 REST | `X-Internal-Service-Key` + `X-Caller-Service` | 3000ms | 5000ms | Fast-fails on 4xx; circuit breaker trips on 3 consecutive 5xx | `Module08ServiceRoutingAndHealthCheckTest` |
| `hyrrapp-jobs` | `hyrrapp-notification-service` | `/internal/notifications/batch`| HTTP/1.1 REST | `X-Internal-Service-Key` + `X-Caller-Service` | 3000ms | 8000ms | Batch partial failure handling; logs error code | `Module14NotificationApiContractAndCompatibilityTest` |
| `hyrrapp-notification-service` | PostgreSQL (Port 5432) | JDBC Connection Pool | TCP (HikariCP) | Password Credentials | 30000ms | N/A | Readiness probe marks service DOWN; liveness remains UP | `Module08NotificationServiceDiscoveryAndHealthTest` |
| `hyrrapp-notification-service` | External SMTP Provider | Port 587 (STARTTLS) / 465 | TCP SMTP | TLS 1.3 + Username/Password | 5000ms | 5000ms | Marked as PERMANENT_FAILURE or RETRYABLE; moves to recovery queue | `Module07NotificationConfigurationAndSecretsValidationTest` |

---

## 3. Resilience & Timeout Policies

### 3.1 Bounded Timeouts
- **Default Connect Timeout:** 3,000 milliseconds (3 seconds).
- **Default Read Timeout:** 5,000 milliseconds (5 seconds).
- **SSE Stream Timeout:** 120,000 milliseconds (2 minutes) with periodic 15-second heartbeat comments (`:keep-alive`).

### 3.2 Circuit Breaker Specification
- **Failure Threshold:** 3 consecutive failures (or 50% failure rate over 10 calls).
- **Open Duration:** 200ms to 9,000ms depending on service configuration.
- **Half-Open Probe:** Permits 1 test request before fully closing the circuit.

### 3.3 Retry Policy
- **Transient Failures Retried:** HTTP 503 Service Unavailable, HTTP 504 Gateway Timeout, connection reset.
- **Client Errors Never Retried:** HTTP 400 Bad Request, HTTP 401 Unauthorized, HTTP 403 Forbidden, HTTP 404 Not Found.
- **Idempotency Requirement:** Automatic retries are restricted to idempotent HTTP methods (`GET`, `PUT`, `DELETE`) or requests bearing an explicit `Idempotency-Key` header.

