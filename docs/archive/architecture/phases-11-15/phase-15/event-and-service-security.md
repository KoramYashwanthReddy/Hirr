# Module 15 — Event-Driven & Service-to-Service Security

## 1. Event Producer & Envelope Validation (`NotificationDomainEventConsumer`)

All canonical domain events arriving at `NotificationDomainEventConsumer.handleCanonicalEventEnvelope(EventEnvelope<?>)` undergo four security checks before inbox deduplication or notification creation:

1. **Approved Producer Identity Check (`APPROVED_EVENT_PRODUCERS`)**:
   - When `envelope.getProducer()` is present, it is normalized and verified against `APPROVED_EVENT_PRODUCERS` (`hyrrapp-application-service`, `hyrrapp-interview-service`, `hyrrapp-identity-service`, `hyrrapp-company-service`, `hyrrapp-jobs-service`, `hyrrapp-profile-service`, `hyrrapp-billing-service`, `hyrrapp-gateway`, `hyrrapp-monolith`, etc.).
   - Events from unrecognized or untrusted producers are rejected and logged without creating notifications.
2. **Supported Schema Version Check (`MAX_SUPPORTED_EVENT_VERSION = 2`)**:
   - Events with `eventVersion < 1` or `eventVersion > 2` are rejected and logged.
3. **Tenant Metadata Consistency Check**:
   - If an active `InternalTenantContext` is bound on the consumer thread and conflicts with `envelope.getTenantId()`, the event is rejected.
   - If the inner `payload` contains a `tenantId` attribute that conflicts with the outer `envelope.getTenantId()`, the event is rejected as a cross-tenant payload tampering attempt.
4. **Privilege Claim Stripping**:
   - Untrusted authorization attributes (`role`, `isAdmin`, `authorized`) inside `payloadMap` are explicitly stripped before downstream processing so an event payload can never grant or escalate permissions.

---

## 2. Durable Consumer Inbox Deduplication

- Validated `EventEnvelope` instances are coordinated through `NotificationConsumerInboxCoordinator.executeIdempotently(...)` backed by the `notification_consumer_inbox` table (`uk_notif_inbox_event_consumer` on `(event_id, consumer_name)`).
- Duplicate event deliveries and stale out-of-order aggregate versions (`aggregate_version <= maxProcessedVersion`) are safely suppressed without re-triggering notification creation or external email dispatch.

---

## 3. Database & Redis Security Assessment

1. **Database Ownership Boundary**:
   - `hyrrapp-notification-service` accesses only its dedicated notification schema (`notifications`, `notification_preferences`, `notification_delivery_records`, `notification_consumer_inbox`, `notification_events`, `webhook_deliveries`) and has zero direct JDBC connections to the monolith database (`NotificationServiceArchitectureTest`).
2. **Redis Dependency Evaluation**:
   - Inspection of `hyrrapp-notification-service` confirmed that **no authentication, authorization, tenant-isolation, or consent decision depends on unverified cache-only state in Redis**.
   - All ownership checks (`NotificationRepository`) and preference/consent evaluations (`NotificationPreferenceRepository`) query the authoritative relational store directly, and `NotificationConsentPolicyEvaluator` fails closed for optional communications if the store is unreachable.

