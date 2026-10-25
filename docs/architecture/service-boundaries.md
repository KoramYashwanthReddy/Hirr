# Service Boundaries & Decoupling Strategy

## 1. Domain Boundary Matrix

HirrApp decomposes business capabilities into autonomous services following Domain-Driven Design (DDD):

```
+-----------------------------------+--------------------+------------------------+-------------------------------+
| Service / Bounded Context         | Authority Type     | Direct DB Access       | Cross-Service Protocol        |
+-----------------------------------+--------------------+------------------------+-------------------------------+
| hyrrapp-gateway                   | Edge Ingress       | None (Stateless)       | HTTP/REST Reverse Proxy       |
| hyrrapp-billing-service           | Microservice       | Subscriptions, Plans   | REST (Signed HMAC) / Events   |
| hyrrapp-notification-service      | Microservice       | Notification History   | REST (Signed HMAC) / Events   |
| hyrrapp (Core Monolith)           | Platform Kernel    | IAM, Jobs, Candidates  | REST (Signed HMAC) / Events   |
+-----------------------------------+--------------------+------------------------+-------------------------------+
```

---

## 2. Communication Standards

1. **Synchronous Ingress**:
   - Clients call Edge Gateway on port 8080.
   - Gateway routes `/api/v1/billing/**` to Billing Service (8083), `/api/v1/notifications/**` to Notification Service (8082), and `/api/**` to Core Backend (8081).
2. **Synchronous Inter-Service**:
   - Internal endpoints live under `/internal/**`.
   - Ingress Gateway unconditionally blocks `/internal/**` for external clients (HTTP 403 `FORBIDDEN_INTERNAL_ROUTE`).
   - Private inter-service calls must include `X-Internal-Timestamp` and `X-Internal-Signature` (HMAC-SHA256).
3. **Asynchronous Inter-Service**:
   - Outbox pattern writes domain events to `outbox_events` atomically with entity updates.
   - Consumers process events idempotently using unique message keys.
