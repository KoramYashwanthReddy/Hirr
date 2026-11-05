# HirrApp Notification & Email Microservices — Event Contract Governance

**Document Reference:** `docs/architecture/notification-event-contract-governance.md`  
**Module:** Module 09 — Event-Driven Architecture, Message Broker Integration & Event Contract Governance  
**Status:** Approved & Implemented  
**Date:** October 31, 2026  
**Audience:** Principal Architects, Lead Engineers, Schema Governance Committee  

---

## 1. Overview & Governance Objectives

This document establishes the schema evolution policies, versioning standards, backward compatibility guarantees, and contract test requirements across the HirrApp messaging ecosystem.

---

## 2. Canonical Event Envelope Specification

All domain events must conform to `EventEnvelope<T>`:

```java
public class EventEnvelope<T> {
    private String eventId;          // UUID v4 unique identifier
    private String eventType;        // dot-delimited lowercase domain fact (e.g. "application.status_changed")
    private int eventVersion;        // Positive integer >= 1
    private Instant occurredAt;      // UTC ISO-8601 timestamp
    private String producer;         // Canonical producing service name (e.g. "hyrrapp-application-service")
    private String correlationId;    // End-to-end W3C / distributed tracing identifier
    private String causationId;      // Event ID that triggered this downstream event
    private Long tenantId;           // Scoped multi-tenant company identifier (nullable for global user events)
    private T payload;               // Strongly-typed domain payload DTO
}
```

---

## 3. Schema Evolution & Versioning Rules

HirrApp strictly enforces **Additive, Non-Breaking Schema Evolution**:

### 3.1 Allowed Non-Breaking Changes (Same Version, Minor Increment)
- **Adding Optional Fields:** New fields with safe default values or nullable types may be added without incrementing `eventVersion`.
- **Enriching Metadata:** Adding non-intrusive diagnostic properties to event headers.
- **Consumer Behavior:** Consumers must ignore unknown fields during JSON deserialization (`FAIL_ON_UNKNOWN_PROPERTIES = false`).

### 3.2 Breaking Changes (Mandatory Version Increment)
- Renaming existing fields.
- Removing mandatory fields.
- Changing field data types (e.g. `String` to `Long`).
- Semantic redefinition of existing payload fields.
- **Procedure:** When a breaking change is unavoidable:
  1. Increment `eventVersion` (e.g. `v1` $\to$ `v2`).
  2. The producer must publish both `v1` and `v2` during a staggered deprecation window.
  3. Downstream consumers (`hyrrapp-notification-service`) support both `v1` and `v2` concurrently (`MAX_SUPPORTED_EVENT_VERSION = 2`).
  4. Once all consumers are upgraded, `v1` publication is decommissioned.

---

## 4. Security & Anti-Tampering Rules

1. **Producer Whitelist Verification:** `NotificationDomainEventConsumer` verifies `envelope.getProducer()` against `APPROVED_EVENT_PRODUCERS`. Events from unknown external or unapproved producers are rejected.
2. **Tenant Boundary Verification:** If `envelope.getTenantId()` is present, it must match the active thread tenant context. If `payload.tenantId` is supplied, it must match `envelope.tenantId`. Conflicting tenant overrides are rejected.
3. **Privilege & Credential Stripping:** The consumer actively deletes untrusted privilege escalation fields (`role`, `isAdmin`, `authorized`) and credentials (`password`, `rawToken`, `resetToken`, `verificationToken`) before creating user notifications.

