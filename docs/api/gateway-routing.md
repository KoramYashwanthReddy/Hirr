# Edge API Gateway & Ingress Routing Specification

## 1. Overview & Architecture

The **HirrApp Edge API Gateway** (`hyrrapp-gateway`) runs on port **8080** as the primary edge reverse proxy for all external web browsers, mobile clients, and webhook senders.

It encapsulates the Strangler Fig pattern, transparently decoupling external frontend consumers from the underlying extraction of services from the monolithic core.

```mermaid
sequenceDiagram
    autonumber
    actor Client as External Client / Webhook
    participant Gateway as HirrApp Gateway (Port 8080)
    participant Sanitize as GatewayHeaderSanitizationFilter
    participant Dispatch as GatewayDispatcherController
    participant Billing as Billing Service (Port 8083)
    participant Core as Core Monolith (Port 8081)

    Client->>Gateway: POST /api/v1/billing/checkout
    Note over Client,Gateway: Spoofed 'X-Tenant-Id: 999' or 'X-Internal-Service-Key'
    Gateway->>Sanitize: Inspect ingress headers
    Sanitize-->>Gateway: Strips spoofed internal headers; logs security warning
    Gateway->>Dispatch: Resolve route target
    Dispatch->>Billing: Forward cleaned request (Host: localhost:8083)
    Billing-->>Dispatch: HTTP 200 OK + Subscription JSON
    Dispatch-->>Client: HTTP 200 OK (Hop-by-hop headers stripped)

    Client->>Gateway: GET /internal/notification/health
    Gateway->>Dispatch: Check path pattern
    Dispatch-->>Client: HTTP 403 Forbidden (FORBIDDEN_INTERNAL_ROUTE)
```

---

## 2. Ingress Route Registry

The gateway inspects the request URI prefix and dynamically resolves the downstream microservice host:

| Ingress Route Pattern | Downstream Destination | Default Target Host | Notes |
|---|---|---|---|
| `/api/v1/billing/**` | `hyrrapp-billing-service` | `http://localhost:8083` | Plans, checkout, payment webhooks |
| `/api/v1/notifications/**` | `hyrrapp-notification-service` | `http://localhost:8082` | User notification logs, preferences |
| `/api/**` (All other routes) | `hyrrapp` (Core Monolith) | `http://localhost:8081` | Jobs, candidate profiles, applications |
| `/internal/**` | **BLOCKED AT EDGE** | N/A | Returns HTTP 403 `FORBIDDEN_INTERNAL_ROUTE` |

---

## 3. Edge Security Policies

### 3.1 Inbound Header Sanitization
External callers may attempt to inject internal system headers to impersonate other services or tenants. The `GatewayHeaderSanitizationFilter` strips the following headers before forwarding:
* `X-Internal-Service-Key`
* `X-Caller-Service`
* `X-Internal-Timestamp`
* `X-Internal-Signature`
* `X-Tenant-Id` (overwritten exclusively by trusted JWT validation)

### 3.2 Loopback & Self-Referencing Prevention
If the route registry resolves a downstream target that points back to the gateway itself (`localhost:8080`), forwarding is halted immediately and an HTTP `502 Bad Gateway` error (`SELF_LOOPBACK_PROHIBITED`) is returned to avoid thread exhaustion.

### 3.3 Hop-by-Hop Header Stripping
The forwarding engine removes non-forwardable HTTP/1.1 headers:
* `Connection`
* `Keep-Alive`
* `Proxy-Authenticate`
* `Proxy-Authorization`
* `TE`
* `Trailer`
* `Transfer-Encoding`
* `Upgrade`
* `Host` (rewritten to downstream service host)
