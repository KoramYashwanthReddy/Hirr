# Messaging, InMail & Real-Time Chat Service Architecture Boundary

## 1. Executive Summary

As part of Module 35 migration, HirrApp's messaging, InMail, and real-time chat capabilities have been successfully extracted from monolithic boundaries into an independently deployable microservice: `services/hyrrapp-messaging-service` (Port 8091).

The service strictly adheres to microservices decoupling principles, utilizing scalar foreign keys (zero JPA cross-entity object dependencies), WebSocket STOMP security guards, distributed session tracking, transactional outbox event publishing, and relationship integrity checking with `hyrrapp-social-service`.

---

## 2. Service Boundary & Runtime Specification

| Property | Value | Notes |
| :--- | :--- | :--- |
| **Service Name** | `hyrrapp-messaging-service` | Independently deployable Spring Boot 3.4 microservice |
| **Port** | `8091` | Configurable via `SERVER_PORT` / `MESSAGING_SERVICE_PORT` |
| **Database** | PostgreSQL (`hyrrapp_messaging`) | Isolated in-memory H2 PostgreSQL mode for safe testing |
| **Gateway Prefix** | `/api/v1/conversations/**`, `/api/v1/messages/**`, `/api/v1/inmail/**`, `/ws/**` | Controlled by `cutoverMessaging` toggle in `hyrrapp-gateway` |
| **Internal Endpoints** | `/internal/v1/messaging/**` | Protected by `X-Internal-Service-Key` and `X-Caller-Service` |
| **WebSocket Broker** | STOMP over WebSocket (`/ws`) | With simple in-memory broker (`/topic`, `/queue`) and session registry |
| **Event Outbox** | `messaging_outbox_events` | Emits `MESSAGE_SENT`, `INMAIL_RECEIVED`, `CONVERSATION_CREATED`, `INMAIL_RESPONDED` |

---

## 3. Data Ownership & Schema Isolation

The Messaging Service has exclusive ownership of the messaging domain data. No other service may query or mutate these tables directly:

```mermaid
erDiagram
    CONVERSATION ||--o{ CONVERSATION_PARTICIPANT : contains
    CONVERSATION ||--o{ MESSAGE : contains
    MESSAGE ||--o{ MESSAGE_ATTACHMENT : has
    MESSAGE ||--o{ MESSAGE_READ_RECEIPT : generates
    CONVERSATION ||--o{ INMAIL_MESSAGE : references
    INMAIL_MESSAGE ||--|| MESSAGE : binds

    CONVERSATION {
        bigint id PK
        varchar type "DIRECT, GROUP, INMAIL, SUPPORT"
        varchar title
        bigint creator_id "Scalar ID"
        bigint company_id "Scalar ID"
        timestamp last_message_at
        varchar last_message_preview
        boolean is_archived
    }

    CONVERSATION_PARTICIPANT {
        bigint id PK
        bigint conversation_id FK
        bigint user_id "Scalar ID"
        varchar user_type "CANDIDATE, RECRUITER, ADMIN"
        varchar role "OWNER, ADMIN, MEMBER"
        timestamp joined_at
        timestamp last_read_at
        bigint unread_count
        boolean is_muted
    }

    MESSAGE {
        bigint id PK
        bigint conversation_id FK
        bigint sender_id "Scalar ID"
        varchar sender_name
        varchar type "TEXT, ATTACHMENT, INMAIL, SYSTEM"
        text content
        bigint reply_to_message_id
        boolean is_edited
        boolean is_deleted
        timestamp created_at
    }

    INMAIL_MESSAGE {
        bigint id PK
        bigint conversation_id FK
        bigint message_id FK
        bigint sender_id "Scalar ID"
        bigint recipient_id "Scalar ID"
        bigint company_id "Scalar ID"
        varchar subject
        varchar status "PENDING, ACCEPTED, DECLINED, EXPIRED"
        timestamp sent_at
        timestamp expires_at
        timestamp responded_at
        boolean credit_refunded
    }

    INMAIL_QUOTA {
        bigint id PK
        bigint user_id "Scalar ID"
        bigint company_id "Scalar ID"
        varchar billing_cycle_month "YYYY-MM"
        int total_allowance
        int used_count
        int refunded_count
    }
```

### Decoupling Rules Enforced:
1. **Scalar Keys:** `creatorId`, `userId`, `senderId`, `recipientId`, and `companyId` are stored as scalar numeric identifiers. Zero JPA `@ManyToOne` or `@JoinColumn` references to monolithic `User` or `Company` entities exist.
2. **Social Block Integration:** Communication permission is dynamically checked against `hyrrapp-social-service` (`/internal/v1/social/is-blocked`). If either participant has blocked the other, conversation and message creation are denied with `AccessDeniedException`.

---

## 4. WebSocket & Real-Time Chat Security

### Connection & STOMP Interception
- **Endpoint:** `/ws`
- **Handshake & Connect Frame:** Authenticated via standard JWT bearer token in the `Authorization` header of the STOMP `CONNECT` frame.
- **Session Registry:** Tracks client sessions per user without leaking sensitive identity data.

### Subscription Authorization Guard
- When a client issues a `SUBSCRIBE` command for `/topic/conversations/{id}`, the `MessagingWebSocketAuthInterceptor` verifies that the authenticated user is a registered participant in that specific conversation.
- Unauthorized clients attempting to snoop on other users' conversations have their subscriptions rejected immediately (`AccessDeniedException`).

---

## 5. InMail Business Rules & Credit Lifecycle

1. **Monthly Entitlement Quota:** Recruiters and Pro users receive a monthly InMail allowance partitioned by `billingCycleMonth` (`YYYY-MM`).
2. **Quota Decrement:** Sending an InMail decrements the available quota. If `remainingAllowance <= 0`, the submission is rejected with `BadRequestException`.
3. **Response Credit Guarantee:**
   - When a candidate **declines** an InMail within the validity window (default 14 days), the recruiter is credited back (`refundedCount++`).
   - The credit is restored for immediate reuse within the billing cycle.
4. **Outbox Auditing:** InMail delivery and candidate responses emit durable `INMAIL_RECEIVED` and `INMAIL_RESPONDED` events via the transactional outbox.

---

## 6. Gateway Routing & Cutover Strategy

The API Gateway (`hyrrapp-gateway`) routes traffic based on the `hyrrapp.gateway.cutoverMessaging` configuration toggle:

```mermaid
graph TD
    Client[Browser / Mobile App / Chat UI] --> Gateway[HirrApp API Gateway :8080]
    Gateway -- cutoverMessaging = false --> Monolith[Monolith / Legacy Services :8081]
    Gateway -- cutoverMessaging = true --> MessagingService[HirrApp Messaging Service :8091]
    Gateway -- /internal/v1/messaging/** --> MessagingService
    MessagingService -- /internal/v1/social/is-blocked --> SocialService[HirrApp Social Service :8090]
```

### Default Routes Registered in Gateway:
- `conversations-v1`: `/api/v1/conversations/**`
- `messages-v1`: `/api/v1/messages/**`
- `inmail-v1`: `/api/v1/inmail/**`
- `messaging-ws`: `/ws/**`
- `messaging-internal`: `/internal/v1/messaging/**` (Target: `messaging`, Roles: `INTERNAL_SERVICE`)
