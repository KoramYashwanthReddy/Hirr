# MODULE 06 — SERVICE CATALOG & COMMUNICATION BOUNDARIES

## 1. Canonical Service Identity Model

In HirrApp's distributed architecture, every service is assigned a canonical identifier. Clients and gateways MUST communicate using approved canonical service names or mapped aliases rather than hardcoding IP addresses or unverified hostnames.

### Canonical Identity Naming Conventions
* **Canonical Service Name**: Lowercase kebab-case or short identifier (e.g. `billing`, `notification`, `gateway`, `monolith`).
* **Container / DNS Hostname**: `hirrapp-{canonicalName}` (e.g. `hirrapp-billing`, `hirrapp-notification`).
* **Header Identifier**: Carried in outbound inter-service headers via `X-Caller-Service`.
* **Allowed Whitelist**: Strictly enforced by `InternalServiceEndpointResolver`:
  `{auth, company, jobs, billing, notification, monolith, gateway, user, profile}`.

---

## 2. Comprehensive Service Catalog & Boundary Specifications

### 2.1. HirrApp Monolith (`monolith` / `hirrapp-monolith`)
* **Canonical Name**: `monolith` (alias: `hyrrapp-monolith`)
* **Application Entry Point**: [`com.hyrrapp.HyrrAppApplication`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/HyrrAppApplication.java)
* **Configured Port**: `8080` (HTTP)
* **Health & Readiness Endpoints**:
  * Health Overview: `GET /actuator/health`
  * Liveness Probe: `GET /actuator/health/liveness`
  * Readiness Probe: `GET /actuator/health/readiness`
* **Supported Internal API Routes**:
  * `GET /internal/ping` (Service connectivity test and handshake probe)
* **Authentication Requirements**:
  * Public APIs: Bearer JWT validation via `JwtAuthenticationFilter`.
  * Internal APIs: HMAC-SHA256 signature verification via [`InternalServiceSecurityFilter`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/communication/InternalServiceSecurityFilter.java).
* **Dependencies**:
  * Authoritative PostgreSQL Database (Port 5432)
  * Optional Redis Cache/Cluster (Port 6379, with fail-open fallback to database)
  * Downstream microservices: `hyrrapp-notification-service`, `hyrrapp-billing-service`
* **Database Ownership**:
  * Owns core business schemas: `users`, `companies`, `jobs`, `applications`, `interviews`, `audit_logs`, `outbox_events`.
* **Timeout & Resilience Policies**:
  * Connect Timeout: 3000ms; Read Timeout: 5000ms.
  * Circuit Breaker: 5 consecutive failures trips to OPEN; 10s wait duration.
  * Bulkhead: 25 concurrent calls maximum; 250ms permit acquisition wait.
* **Trace Context & Correlation**:
  * Inbound requests inspected for W3C `traceparent` and `X-Correlation-ID`. If missing, generated via `UUID.randomUUID()`.
  * Outbound calls inject `traceparent`, `X-Correlation-ID`, `X-Request-ID`, and `X-Tenant-ID`.

---

### 2.2. HirrApp API Gateway (`gateway` / `hyrrapp-gateway`)
* **Canonical Name**: `gateway` (alias: `hyrrapp-gateway`, `hirrapp-gateway`)
* **Application Entry Point**: [`com.hyrrapp.gateway.GatewayServiceApplication`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayServiceApplication.java)
* **Configured Port**: `8081` (HTTP)
* **Health & Readiness Endpoints**:
  * `GET /actuator/health` (Aggregated via `GatewayHealthIndicator`)
  * `GET /actuator/health/liveness`
  * `GET /actuator/health/readiness`
* **Supported Internal API Routes**:
  * Reverse proxy dispatcher: `ANY /**` mapped via [`GatewayRouteRegistry`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayRouteRegistry.java).
  * Direct routes: `/api/v1/billing/**` -> `billing`; `/api/v1/notifications/**` -> `notification`; all others -> `monolith`.
* **Authentication Requirements**:
  * Strips spoofed internal headers via [`GatewayHeaderSanitizationFilter`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayHeaderSanitizationFilter.java).
  * Authenticates and forward-signs requests using internal HMAC when routing downstream.
* **Dependencies**:
  * Downstream targets: `monolith`, `billing`, `notification`.
* **Database Ownership**: Stateless (No authoritative database).
* **Timeout & Resilience Policies**:
  * Forwarding Connect Timeout: 2000ms; Read Timeout: 5000ms.
  * Failures return RFC 7807 compliant `GatewayErrorResponse` (HTTP 502 Bad Gateway / 504 Gateway Timeout).
* **Trace Context & Correlation**:
  * Root boundary: generates or propagates W3C `traceparent` and `X-Correlation-ID` on all forwarded requests.

---

### 2.3. HirrApp Notification Service (`notification` / `hyrrapp-notification-service`)
* **Canonical Name**: `notification` (alias: `hyrrapp-notification`, `hirrapp-notification`)
* **Application Entry Point**: [`com.hyrrapp.notification.NotificationServiceApplication`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/NotificationServiceApplication.java)
* **Configured Port**: `8082` (HTTP)
* **Health & Readiness Endpoints**:
  * `GET /actuator/health`
  * `GET /actuator/health/liveness`
  * `GET /actuator/health/readiness`
* **Supported Internal API Routes**:
  * `POST /internal/notifications/dispatch`: Dispatches email, SMS, or in-app notifications.
  * `POST /internal/notifications/webhook`: Outbound webhook delivery with HMAC verification.
* **Authentication Requirements**:
  * Secured via `InternalServiceSecurityFilter`. Requires valid HMAC-SHA256 signature, fresh timestamp (<300s drift), and unique replay nonce.
* **Dependencies**:
  * Authoritative `notification_db` (or test isolated H2).
  * External SMTP server / SendGrid / Twilio API.
* **Database Ownership**:
  * Tables: `notification_events`, `webhook_delivery_records`.
* **Timeout & Resilience Policies**:
  * Connect Timeout: 3000ms; Read Timeout: 5000ms.
  * Circuit Breaker configured on external notification providers (trip on 3 failures; 15s wait duration).
* **Trace Context & Correlation**:
  * Preserves W3C `traceparent` across notification dispatch and audit records.

---

### 2.4. HirrApp Billing & Subscriptions Service (`billing` / `hyrrapp-billing-service`)
* **Canonical Name**: `billing` (alias: `hyrrapp-billing`, `hirrapp-billing`)
* **Application Entry Point**: [`com.hyrrapp.billing.BillingServiceApplication`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-billing-service/src/main/java/com/hyrrapp/billing/BillingServiceApplication.java)
* **Configured Port**: `8083` (HTTP)
* **Health & Readiness Endpoints**:
  * `GET /actuator/health`
  * `GET /actuator/health/liveness`
  * `GET /actuator/health/readiness`
* **Supported Internal API Routes**:
  * `GET /internal/billing/entitlements/{companyId}`: Real-time query of active subscriptions, plan tiers, and usage limits.
  * `POST /internal/billing/checkout`: Initiates subscription checkout and generates signed payment payload.
  * `POST /internal/billing/webhook/payment`: Ingests payment gateway webhooks with cryptographic signature verification.
* **Authentication Requirements**:
  * Internal endpoints require HMAC-SHA256 verification and tenant context match.
  * Public webhooks require payment provider webhook signature verification (e.g. Razorpay HMAC).
* **Dependencies**:
  * Authoritative `billing_db` (or test isolated H2).
  * External Payment Gateways (Razorpay / Stripe).
* **Database Ownership**:
  * Tables: `subscription_plans`, `company_subscriptions`, `billing_invoices`, `payment_records`.
* **Timeout & Resilience Policies**:
  * Connect Timeout: 3000ms; Read Timeout: 5000ms.
  * Strict idempotency requirement: non-idempotent operations must provide `Idempotency-Key` or payment reference ID.
* **Trace Context & Correlation**:
  * Preserves W3C `traceparent` throughout checkout and subscription lifecycle transitions.

---

## 3. Communication Boundaries & Anti-SSRF Rules

```mermaid
graph TD
    Client[External Client] -->|Public TLS HTTP| GW[HirrApp Gateway :8081]
    GW -->|Sanitize Headers & Mint HMAC| GW
    GW -->|Internal REST + HMAC + Trace| MONO[HirrApp Monolith :8080]
    GW -->|Internal REST + HMAC + Trace| BILL[Billing Service :8083]
    GW -->|Internal REST + HMAC + Trace| NOTIF[Notification Service :8082]
    MONO -->|Internal REST + HMAC + Idempotency-Key| BILL
    MONO -->|Internal REST + HMAC| NOTIF
```

### Strict Boundary Invariants:
1. **No Direct External Access to Internal Endpoints**: Routes starting with `/internal/**` are rejected by the gateway from external callers or filtered out.
2. **Anti-SSRF Parameter Validation**: Client-supplied request parameters or headers can never dictate internal destination URLs. All destinations are strictly resolved via `InternalServiceEndpointResolver` against the canonical service whitelist.
3. **Internal Key Confidentiality**: The internal HMAC secret (`hyrrapp.services.internal-service-key`) is never shared with external clients and is stripped if injected in ingress requests.
