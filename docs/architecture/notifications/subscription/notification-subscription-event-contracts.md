# Notification & Email Microservices — Subscription Event Contract Governance

## 1. Canonical Event Envelope Specification
All asynchronous communication between `hyrrapp-billing-service` and `hyrrapp-notification-service` is encapsulated in the canonical CloudEvents-inspired `EventEnvelope<T>` defined in `com.hyrrapp.common.event.EventEnvelope`:

```json
{
  "eventId": "f7b11d9a-4e2b-4567-8910-123456789abc",
  "eventType": "subscription.activated",
  "eventVersion": 1,
  "occurredAt": "2026-10-31T21:45:00.000Z",
  "producer": "hyrrapp-billing-service",
  "correlationId": "c-trace-9876543210",
  "tenantId": 1001,
  "aggregateType": "CompanySubscription",
  "aggregateId": "5001",
  "payload": {
    "subscriptionId": 5001,
    "companyId": 1001,
    "planCode": "PRO",
    "planVersion": 1,
    "previousStatus": null,
    "newStatus": "ACTIVE",
    "transitionReason": "Initial checkout",
    "currentPeriodStart": "2026-10-31T21:45:00",
    "currentPeriodEnd": "2026-11-30T21:45:00",
    "billingEmail": "billing@company1001.com",
    "actorId": "SYSTEM"
  }
}
```

---

## 2. Payload Schema & Type Hierarchy

The payload contract is canonically defined in `com.hyrrapp.common.contract.event.payload.SubscriptionLifecycleEventPayload`:

```java
public class SubscriptionLifecycleEventPayload {
    private Long subscriptionId;
    private Long companyId;
    private String planCode;
    private Integer planVersion;
    private String previousStatus;
    private String newStatus;
    private String transitionReason;
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private LocalDateTime cancelEffectiveAt;
    private String actorId;
    private String billingEmail;
    private Instant occurredAt;
}
```

### 2.1 Required vs. Optional Fields

| Field Name | Type | Requirement | Nullable | Validation Invariants |
| :--- | :--- | :--- | :--- | :--- |
| **`subscriptionId`** | `Long` | **Required** | No | Positive non-zero entity ID. |
| **`companyId`** | `Long` | **Required** | No | Must exactly match `envelope.tenantId`. |
| **`planCode`** | `String` | **Required** | No | Valid catalog plan code (`FREE`, `PREMIUM`, `PRO`). |
| **`newStatus`** | `String` | **Required** | No | Valid `CompanySubscription.Status` enum string. |
| **`planVersion`** | `Integer` | Optional | Yes | Monotonic version for ordering & entitlement snapshot. |
| **`previousStatus`** | `String` | Optional | Yes | Status before state machine transition. |
| **`transitionReason`** | `String` | Optional | Yes | Human or system narrative explaining transition. |
| **`currentPeriodStart`**| `LocalDateTime` | Optional | Yes | Start of current active billing window. |
| **`currentPeriodEnd`** | `LocalDateTime` | Optional | Yes | End of billing cycle / renewal deadline. |
| **`cancelEffectiveAt`** | `LocalDateTime` | Optional | Yes | Effective timestamp for scheduled cancellation. |
| **`billingEmail`** | `String` | Optional | Yes | Valid email format if provided; used for recipient resolution. |
| **`actorId`** | `String` | Optional | Yes | `"SYSTEM"`, `"USER"`, `"SCHEDULER"`, or admin user ID. |

---

## 3. Contract Versioning & Compatibility Rules

### 3.1 Versioning Scheme
- **`eventVersion`** in `EventEnvelope` is an integer:
  - Initial version: `1`
  - Max supported version: `2` (`MAX_SUPPORTED_EVENT_VERSION = 2` in `NotificationDomainEventConsumer`)
- Events with version `< 1` or `> 2` are rejected immediately to protect against unverified contract drift.

### 3.2 Additive Compatibility (Backward & Forward)
- **JSON Unknown Properties**: Both producers and consumers annotate payload models with `@JsonIgnoreProperties(ignoreUnknown = true)`. New optional fields may be introduced by the producer without breaking existing consumers.
- **Null Safety**: Consumers must never assume optional fields are populated; default fallbacks are required.
- **No Field Semantic Mutations**: An existing field (e.g. `companyId`) must never change its semantic meaning or type in subsequent minor versions.

### 3.3 Breaking Change Governance (Module 41)
If a non-additive, breaking change is necessary (e.g., restructuring the payload into composite objects or renaming mandatory keys):
1. Increment `eventVersion` to `2`.
2. Support dual-version publishing or deploy consumers supporting both Version 1 and Version 2 simultaneously.
3. Observe and verify consumption metrics before deprecating Version 1.

---

## 4. Contract Validation Invariants

```mermaid
flowchart TD
    Envelope["Inbound EventEnvelope"] --> V1{Producer Approved?}
    V1 -->|No| R1["Reject: Unauthorized Producer"]
    V1 -->|Yes| V2{Version 1 <= v <= 2?}
    V2 -->|No| R2["Reject: Unsupported Version"]
    V2 -->|Yes| V3{Tenant Context Matches?}
    V3 -->|No| R3["Reject: Forged Cross-Tenant Override"]
    V3 -->|Yes| V4{Required Fields Present?}
    V4 -->|No| R4["Reject: Malformed Event Payload"]
    V4 -->|Yes| V5{Aggregate Version >= Latest?}
    V5 -->|No| S1["Suppress: Stale / Out-of-Order Event"]
    V5 -->|Yes| Accept["Execute Idempotent Notification Creation"]
```

