# Notification Service Boundary Matrix & Interaction Model

## 1. Boundary Matrix Overview

This matrix specifies the interface contracts, boundary rules, data ownership boundaries, and communication protocols between `hyrrapp-notification-service` and adjacent domain boundaries across the HirrApp ecosystem.

```mermaid
flowchart TD
    subgraph Clients["Edge & Clients"]
        GW[hyrrapp-gateway :8080]
    end

    subgraph CoreServices["Domain Microservices"]
        AUTH[hyrrapp-identity-service]
        BILL[hyrrapp-billing-service]
        JOB[hyrrapp-job-service]
        INTV[hyrrapp-interview-service]
    end

    subgraph NotificationBoundary["hyrrapp-notification-service :8086"]
        API[REST Admin & Tenant APIs]
        CONSUMER[Kafka Event Listeners]
        CORE[Notification & Email Engine]
        STORE[(PostgreSQL :5432<br/>notification_*)]
        CACHE[(Redis :6379<br/>notif:*)]
    end

    subgraph ExternalProviders["External Gateways"]
        MAIL[Mailgun / SendGrid]
        SMS[Twilio / SMS Gateway]
    end

    GW -->|Forward API Calls with JWT| API
    AUTH -.->|Kafka: UserRegisteredEvent| CONSUMER
    BILL -.->|Kafka: InvoiceGeneratedEvent| CONSUMER
    JOB -.->|Kafka: ApplicationStatusChangedEvent| CONSUMER
    INTV -.->|Kafka: InterviewScheduledEvent| CONSUMER

    API --> CORE
    CONSUMER --> CORE
    CORE --> STORE
    CORE --> CACHE
    CORE -->|Resilient Outbound Dispatch| ExternalProviders
```

---

## 2. Interaction & Communication Protocols

| Service Boundary | Protocol | Direction | Payload Contract | SLA / Timeout | Fallback Behavior |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **API Gateway** | REST / HTTPS | Inbound | OpenTelemetry Baggage + Bearer JWT | P99 < 150ms | 429 / 503 circuit-breaker return |
| **Identity Service** | Kafka Event | Inbound Async | `UserRegisteredEvent` (v1) | At-least-once delivery | Dead Letter Queue (`dlq.notification.events`) |
| **Job & Recruitment** | Kafka Event | Inbound Async | `JobApplicationStateChangedEvent` (v1) | At-least-once delivery | Retry with exponential backoff up to 5 attempts |
| **Interview Service** | Kafka Event | Inbound Async | `InterviewScheduledEvent` (v1) | Immediate dispatch | Outbox reconciliation worker retry |
| **Billing Service** | Kafka Event | Inbound Async | `InvoicePaymentProcessedEvent` (v1) | High priority queue | Dead Letter Queue with alert |
| **Mailgun / SendGrid** | HTTPS REST | Outbound Sync | MIME / Form multipart | Connect: 2s, Read: 5s | Secondary provider failover (Mailgun -> SendGrid -> Mock) |
| **Twilio SMS** | HTTPS REST | Outbound Sync | JSON Payload | Connect: 2s, Read: 4s | Log failure, suppress retry for permanent invalid number |

---

## 3. Data Ownership & Storage Boundaries

1. **Dedicated Database Tables**:
   - `notification_preferences`
   - `notification_templates`
   - `notification_deliveries`
   - `tenant_notification_configs`
   - `notification_feature_flags`
   - `notification_provider_configs`
   - `notification_audit_log`
2. **Strict Storage Invariants**:
   - PostgreSQL port **5432** preserved across all environments.
   - Zero foreign keys across database schema boundaries.
   - Zero cross-service joins or database queries.
   - Zero destructive drops or truncations in migration scripts.
3. **Redis Cache Namespace**:
   - Key prefix: `notif:tenant:{companyId}:*`
   - Strict TTL expiration (1h to 24h depending on cache tier).
   - Zero `FLUSHALL` or `FLUSHDB` commands.

