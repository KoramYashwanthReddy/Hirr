# Module 25 — Security, Privacy, and Tenant Isolation Architecture

## 1. Threat Model & Risk Assessment

A real-time notification subsystem is vulnerable to multiple attack vectors if not secured with defense-in-depth principles:

| Threat Vector | Potential Impact | Module 25 Countermeasure |
|:---|:---|:---|
| **Eavesdropping on SSE Stream** | Unauthorized actor reads another user's incoming alerts | Mandatory single-use stream ticket bound to `userId` and `tenantId`; URLs cannot be sniffed or replayed. |
| **Cross-Tenant Notification Leakage**| Recruiter in Company A receives candidate alerts for Company B | Strict tenant scoping in `NotificationPrincipal` and `InternalTenantContext`; SSE connections check tenant boundaries. |
| **Credential Exposure in Logs** | Bearer JWT leaked into access logs via query parameters | Stream ticket pattern: only an opaque, 30s single-use ticket appears in the URL, never a JWT. |
| **Resource Starvation / DoS** | Malicious actor opens thousands of SSE connections | Global cap (5,000 connections) and per-user cap (5 connections); oldest streams evicted. |
| **Unauthorized Push Subscription Mutation** | Attacker deletes or overrides another user's push endpoint | `PushSubscriptionRepository` enforces `WHERE user_id = :userId AND endpoint = :endpoint`. |
| **Privacy Breach via OS Notification Tray** | Sensitive candidate info displayed on locked screen | Minimal push payloads containing only generic titles and opaque IDs. |

---

## 2. Authentication & Authorization Enforcement

```mermaid
flowchart TD
    Req["Incoming Request to /stream"] --> CheckTicket{"Does URL have ?ticket=...?"}
    
    CheckTicket -- "Yes" --> Consume["SseStreamTicketService.consumeTicket(ticket)"]
    Consume --> ValidTicket{"Is Ticket Valid & Not Expired?"}
    ValidTicket -- "Yes" --> AuthPrincipal["Set Principal (userId, tenantId)\nDelete Ticket from Memory"]
    ValidTicket -- "No / Already Used" --> Reject401["Return HTTP 401 Unauthorized\n(BadCredentialsException)"]
    
    CheckTicket -- "No" --> CheckHeader{"Does Request have\nAuthorization: Bearer <jwt>?"}
    CheckHeader -- "Yes" --> ValidateJwt["Validate JWT Signature & Claims"]
    ValidateJwt --> ValidJwt{"Is JWT Valid?"}
    ValidJwt -- "Yes" --> SetJwtPrincipal["Set Principal from SecurityContext"]
    ValidJwt -- "No" --> Reject401
    
    CheckHeader -- "No" --> Reject401

    AuthPrincipal --> RegisterStream["SseConnectionRegistry.registerConnection(userId, tenantId)"]
    SetJwtPrincipal --> RegisterStream
    RegisterStream --> EmitHandshake["Send 'connected' Event\nReturn SseEmitter (200 OK)"]
```

---

## 3. Multi-Tenant Data Isolation

### 3.1 Tenant Context Binding
1. When generating a stream ticket, the caller's tenant ID (`principal.getCompanyId()`) is stamped onto the `StreamTicket`.
2. When the SSE connection is established, the connection record retains this `tenantId`.
3. Push subscriptions in `notification_push_subscriptions` mandate a non-null `tenant_id` corresponding to the user's organization.
4. Database queries filter by `tenant_id` (`findActiveSubscriptions`, `countTenantSafeByUserIdAndStatus`), preventing cross-tenant leakage.

### 3.2 Subscription Ownership
Users can only modify or delete their own subscriptions:
```java
@Transactional
public void unsubscribe(Long userId, String endpoint) {
    pushSubscriptionRepository.updateSubscriptionStatus(userId, endpoint, PushSubscriptionStatus.UNSUBSCRIBED);
}
```
If User 801 attempts to unsubscribe an endpoint belonging to User 802, the query updates 0 rows and has no effect on User 802's subscriptions.

---

## 4. Privacy & Data Minimization

- **No PII in SSE**: Events contain only numbers (`notificationId: 101`, `unreadCount: 4`) and event types.
- **No PII in Push**: Payloads do not include candidate names, emails, phone numbers, or job offer compensation.
- **GDPR / CCPA Compliance**: Push subscriptions are tied to explicit opt-in (`Notification.requestPermission()`) and can be revoked at any time via the unsubscribe endpoint.

