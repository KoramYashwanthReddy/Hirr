# Notification & Email Microservices — Subscription Security & Tenant Isolation Matrix

## 1. Overview
The integration between `hyrrapp-billing-service` and `hyrrapp-notification-service` handles commercial workspace events, billing transactions, and tenant status changes.

This document details the **Security & Tenant Isolation Architecture** governing this interaction boundary.

---

## 2. Security Controls & Trust Model

```mermaid
flowchart LR
    Producer["hyrrapp-billing-service<br/>(Authenticated Producer)"] -->|EventEnvelope + JWT / HMAC| Broker["Kafka Broker / RabbitMQ<br/>(TLS + Scram-SHA-512)"]
    Broker --> Consumer["NotificationDomainEventConsumer<br/>(Tenant & Producer Guard)"]
    
    subgraph Security Checks in Consumer
        P1["1. Producer Whitelist Check"]
        P2["2. Tenant Integrity Check (envelope vs payload)"]
        P3["3. Sanitization (Strip Passwords, Tokens, Roles)"]
        P4["4. Tenant Context Isolation (InternalTenantContext)"]
    end
    
    Consumer --> P1
    P1 --> P2
    P2 --> P3
    P3 --> P4
```

| Security Dimension | Threat Addressed | Enforcement Mechanism | Failure Action |
| :--- | :--- | :--- | :--- |
| **Producer Identity** | Rogue service spoofing billing events | Producer whitelist check (`APPROVED_EVENT_PRODUCERS` in `NotificationDomainEventConsumer`) | Event discarded; warning logged with producer ID. |
| **Cross-Tenant Overrides** | Malicious tenant injecting forged `companyId` in payload | Strict comparison: `envelope.tenantId.equals(payload.companyId)` | Event dropped immediately; logged as cross-tenant forgery. |
| **Active Context Isolation** | Thread context pollution in async workers | `InternalTenantContext.getCompanyId()` check against envelope tenant | Event rejected if thread belongs to mismatched tenant. |
| **Sensitive Field Injection** | Attacker embedding privilege escalation claims (`role="ADMIN"`) or credentials in JSON | Explicit stripping of `role`, `isAdmin`, `authorized`, `password`, `rawToken`, `resetToken` | Stripped before notification creation or rendering. |
| **Internal REST Protection** | Unauthorized queries to billing entitlements | Mutual HMAC SHA-256 signature (`X-Internal-Service`, `X-Internal-Signature`, `X-Nonce`, `X-Timestamp`) | HTTP 401 Unauthorized / HTTP 403 Forbidden. |
| **Database Data Leakage** | Notification service querying billing DB directly | Zero shared databases. PostgreSQL schemas `billing_db` and `notification_db` are strictly isolated. | Structural architectural invariant. |

---

## 3. Sensitive Data Redaction & Sanitization

The following fields are strictly excluded from event payloads and stripped by the consumer:
- `password`, `newPassword`
- `rawToken`, `resetToken`, `verificationToken`
- `providerSecret`, `creditCardNumber`, `cvv`
- `role`, `isAdmin`, `authorized` (prevents privilege injection)
- `internalNotes`, `recruiterNotes`, `privateAssessment`

---

## 4. Cross-Tenant Verification Evidence

The security controls were verified through automated tests:
1. **`testCrossTenantPayloadMismatchRejected`** (`Module26SubscriptionNotificationIntegrationTest`):
   - Authenticated tenant in envelope: `2005L`.
   - Forged company ID in payload: `9999L`.
   - **Result**: Event immediately rejected; 0 notifications created in `notification_db`; 0 inbox records saved.
2. **`testUnauthorizedProducerRejected`** (`Module26SubscriptionNotificationIntegrationTest`):
   - Producer set to `"rogue-external-system"`.
   - **Result**: Event dropped; 0 notifications created.
3. **`testCrossTenantIsolationOnLifecycleEndpoints`** (`Module26SubscriptionLifecycleAndBillingTest`):
   - Tenant 999 attempts to query Tenant 1008's subscription summary, history, or cancel Tenant 1008's subscription.
   - **Result**: HTTP 403 Forbidden with `{ "code": "FORBIDDEN" }`.

