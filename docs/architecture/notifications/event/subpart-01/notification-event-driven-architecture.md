# HirrApp Notification & Email Microservices — Event-Driven Architecture

**Document Reference:** `docs/architecture/notification-event-driven-architecture.md`  
**Module:** Module 09 — Event-Driven Architecture, Message Broker Integration & Event Contract Governance  
**Status:** Approved & Implemented  
**Date:** October 31, 2026  
**Audience:** Principal Architects, Distributed Systems Specialists, Messaging Engineers  

---

## 1. Executive Summary & Architectural Overview

The HirrApp platform employs an **Event-Driven Architecture (EDA)** to asynchronously decouple upstream recruitment domains (Jobs, Applications, Interviews, Identity, Billing) from downstream notification and email delivery execution.

### Core Architectural Decisions:
1. **Canonical Event Envelope Pattern:** All cross-service events are encapsulated in a strictly typed `EventEnvelope<T>` containing event identity (`eventId`), canonical event type (`eventType`), schema version (`eventVersion`), occurrence timestamp (`occurredAt`), producer identifier (`producer`), correlation metadata (`correlationId`, `causationId`), and tenant context (`tenantId`).
2. **Hybrid Broker Topology:**
   - **Durable Domain Messaging (Kafka / Enterprise Event Bus):** High-reliability domain events (`user.registered`, `application.status_changed`, `interview.scheduled`, `billing.payment_completed`) flow through durable topics partitioned by aggregate ID.
   - **Ephemeral Streaming (Redis Pub/Sub):** Low-latency push notifications and live SSE badge counters flow over in-memory Redis Pub/Sub channels (`notifications:stream:{userId}`).
3. **Consumer-Side Guardrails:** `NotificationDomainEventConsumer` enforces producer whitelisting, schema version bounding ($\le 2$), tenant isolation, payload sanitization (stripping sensitive/privileged fields like `password`, `rawToken`, `role`), and duplicate protection.

---

## 2. Event-Driven Workflow Architecture

```
┌────────────────────────────────────────────────────────────────────────┐
│                        Upstream Event Producers                        │
│   (Identity, Jobs, Application, Interview, Billing Microservices)     │
└───────────────────────────────────┬────────────────────────────────────┘
                                    │ Publishes EventEnvelope<T>
                                    ▼
┌────────────────────────────────────────────────────────────────────────┐
│            Durable Message Broker (Kafka / Enterprise Event Bus)       │
│  - Topic: hyrrapp.domain.user-events                                   │
│  - Topic: hyrrapp.domain.application-events                            │
│  - Topic: hyrrapp.domain.interview-events                              │
│  - Topic: hyrrapp.domain.billing-events                                │
└───────────────────────────────────┬────────────────────────────────────┘
                                    │ Consumes EventEnvelope
                                    ▼
┌────────────────────────────────────────────────────────────────────────┐
│             hyrrapp-notification-service (Consumer Engine)             │
│  1. Producer Identity Verification (APPROVED_EVENT_PRODUCERS)          │
│  2. Schema Version Compatibility Check (version <= 2)                  │
│  3. Tenant Boundary Verification (envelope.tenantId == activeTenant)   │
│  4. Privilege & Credential Stripping (strip password, token, role)     │
│  5. Idempotency Guard (Deduplication on eventId)                       │
│  6. Mapping to NotificationCommand (Type, Template, Priority)          │
└──────────────────┬──────────────────────────────────┬──────────────────┘
                   │                                  │
                   ▼                                  ▼
┌──────────────────────────────────────┐  ┌──────────────────────────────┐
│       Database Persistence           │  │ Realtime Dispatch (Redis)    │
│  - Save Notification Record          │  │ - Redis Pub/Sub Channel      │
│  - Transition Lifecycle State        │  │ - SSE / WebSocket Emitter    │
└──────────────────────────────────────┘  └──────────────────────────────┘
```

---

## 3. Synchronous vs. Asynchronous Communication Boundaries

| Scenario | Mode | Transport | Reason for Selection |
| :--- | :--- | :--- | :--- |
| **Notification Creation via User Actions** | Asynchronous Event | Kafka / Event Bus | Decouples business transaction from email/push latency; guarantees eventual delivery. |
| **Direct System Alert from Microservice** | Synchronous REST | HTTP POST `/internal/notifications/send` | Immediate acceptance acknowledgment required by caller. |
| **Real-time In-App Notification Delivery** | Asynchronous Stream | Server-Sent Events / Redis Pub/Sub | Real-time push to connected browser sessions without polling. |
| **Email Delivery Webhook Ingestion** | Synchronous Ingress | HTTP POST `/api/notifications/email/webhook` | External ESP (SendGrid/Mailgun) requires immediate HTTP 200/202 confirmation. |

---

## 4. Delivery Semantics & Failure Policies

1. **At-Least-Once Delivery:** Network retransmissions and broker consumer rebalances may deliver duplicate events. Consumers must not assume exactly-once delivery.
2. **Idempotent Processing:** Event IDs are recorded in `DefaultEventIdempotencyGuard` / `notification_inbox` table. Duplicate events with the same `eventId` are discarded with log warning: `IDEMPOTENCY SKIP: Event [...] already processed`.
3. **Quarantine / Dead-Letter Queue:** Events that fail processing after 3 retry attempts are moved to `DefaultEventQuarantineRegistry` with root cause diagnostics for operator inspection.

