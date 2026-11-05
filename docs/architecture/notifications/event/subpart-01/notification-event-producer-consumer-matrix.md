# HirrApp Notification & Email Microservices — Event Producer/Consumer Matrix

**Document Reference:** `docs/architecture/notification-event-producer-consumer-matrix.md`  
**Module:** Module 09 — Event-Driven Architecture, Message Broker Integration & Event Contract Governance  
**Status:** Approved & Implemented  
**Date:** October 31, 2026  
**Audience:** Platform Architects, Integration Specialists, QA Automation Leads  

---

## 1. Overview

This matrix maps every event interaction across producing services, messaging transports, event contract types, and downstream consumers.

---

## 2. Event Interaction Matrix

| Producing Service | Event Type | Broker / Topic | Consuming Service | Consumer Component | Delivery Semantics | Failure Handling | Verification Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `hyrrapp-identity-service` | `user.registered` | `hyrrapp.domain.user-events` | `hyrrapp-notification-service` | `NotificationDomainEventConsumer` | At-least-once | 3 retries $\to$ Quarantine | `PASS` |
| `hyrrapp-identity-service` | `user.password_reset`| `hyrrapp.domain.user-events` | `hyrrapp-notification-service` | `NotificationDomainEventConsumer` | At-least-once | 3 retries $\to$ Quarantine | `PASS` |
| `hyrrapp-application-service`| `application.submitted`| `hyrrapp.domain.application-events`| `hyrrapp-notification-service` | `NotificationDomainEventConsumer` | At-least-once | Idempotency Skip on duplicate | `PASS` |
| `hyrrapp-application-service`| `application.status_changed`| `hyrrapp.domain.application-events`| `hyrrapp-notification-service` | `NotificationDomainEventConsumer` | At-least-once | Tenant check + sanitization | `PASS` |
| `hyrrapp-interview-service` | `interview.scheduled` | `hyrrapp.domain.interview-events` | `hyrrapp-notification-service` | `NotificationDomainEventConsumer` | At-least-once | Produces IN_APP + EMAIL | `PASS` |
| `hyrrapp-interview-service` | `interview.rescheduled` | `hyrrapp.domain.interview-events` | `hyrrapp-notification-service` | `NotificationDomainEventConsumer` | At-least-once | Updates existing notification | `PASS` |
| `hyrrapp-interview-service` | `interview.cancelled` | `hyrrapp.domain.interview-events` | `hyrrapp-notification-service` | `NotificationDomainEventConsumer` | At-least-once | Urgent priority email dispatch | `PASS` |
| `hyrrapp-billing-service` | `billing.payment_completed`| `hyrrapp.domain.billing-events`| `hyrrapp-notification-service` | `NotificationDomainEventConsumer` | At-least-once | Binds company tenant context | `PASS` |
| `hyrrapp-jobs-service` | `job.published` | `hyrrapp.domain.job-events` | `hyrrapp-notification-service` | `NotificationDomainEventConsumer` | At-least-once | Generates candidate job alert | `PASS` |
| `hyrrapp-notification-service`| `notification.dispatched`| `notifications:stream:{userId}` (Redis) | Browser UI / SSE Emitter | `NotificationStreamController` | Ephemeral Pub/Sub | Dropped if browser disconnected | `PASS` |

---

## 3. Idempotency & Deduplication Control

Consumers track processed `eventId` values within a sliding time window (60 seconds in memory / 24 hours in Redis/PostgreSQL).
- When a redelivered message with an already acknowledged `eventId` is detected:
  - The message is marked as an idempotency skip.
  - No duplicate notification records or duplicate email transmissions are created.
  - An informational log warning is emitted: `IDEMPOTENCY SKIP: Event [id] already processed`.

