# Module 11 — Notification Service Architecture & Service Boundary

## 1. Executive Summary

As part of HirrApp's staged migration to independently deployable microservices across its 50-module roadmap, **Module 11 establishes the architectural foundation for the Notification Service**.

Prior to this module, notification logic was fragmented across monolithic helper classes and an emerging extracted service in `services/hyrrapp-notification-service`. Module 11 establishes the formal **Notification Service boundary, canonical domain model, explicit lifecycle state machine, multi-channel abstraction, and Module 09 event-driven integration**.

### Core Architectural Principle
> **A notification request being accepted by the domain does not imply that an email, push notification, or SMS was successfully delivered.**
> Channel intent is strictly decoupled from channel delivery execution, and notification domain records are isolated from identity, company, and application domain databases.

---

## 2. Service Boundary & Data Ownership

```mermaid
flowchart TD
    subgraph IdentityService ["hyrrapp-identity-service"]
        USER_DATA[User Credentials & Core Identity]
    end

    subgraph CompanyService ["hyrrapp-company-service"]
        TENANT_DATA[Tenant / Company Membership]
    end

    subgraph ApplicationService ["hyrrapp-applications-service"]
        APP_DATA[Recruitment & Candidate Workflow]
    end

    subgraph NotificationBoundary ["hyrrapp-notification-service Boundary (Module 11)"]
        NOTIF_DOMAIN[Notification Domain Record<br/>Intent, Recipient ID, Category]
        LIFECYCLE[Notification Lifecycle Manager<br/>ACCEPTED -> PENDING -> PROCESSING -> COMPLETED]
        PREFERENCES[Notification Preferences<br/>Category & Channel Suppression]
        DELIV_RECORD[Delivery Audit Records<br/>Attempts, Provider References]
        INBOX_STORE[Persistent In-App User Inbox]
    end

    APP_DATA -- Canonical EventEnvelope --> NOTIF_DOMAIN
    USER_DATA -. Authoritative User Query .-> NOTIF_DOMAIN
    TENANT_DATA -. Tenant Scope Assertion .-> NOTIF_DOMAIN
    NOTIF_DOMAIN --> LIFECYCLE
    LIFECYCLE --> PREFERENCES
    PREFERENCES --> DELIV_RECORD
    PREFERENCES --> INBOX_STORE
```

### 2.1 Domain Responsibility Matrix

| Data Concept | Authoritative Owner | Notification Service Relationship |
| :--- | :--- | :--- |
| **Notification Requests & Lifecycle** | **`hyrrapp-notification-service`** | **Authoritative Owner**. Controls creation, state transitions, expiration, and user inbox representation. |
| **User Identity & Credentials** | `hyrrapp-identity-service` | **External Reference**. Stores only non-authoritative `userId` and `userEmail` references; never stores passwords or auth tokens. |
| **Company & Tenant Membership** | `hyrrapp-company-service` | **External Reference**. Captures `tenantId` in context for multi-tenant isolation; does not alter company profiles. |
| **Email Provider Infrastructure** | External ESP (e.g. AWS SES / SendGrid) | **Transport Detail**. Provider responses are mapped to `NotificationDeliveryRecord`, decoupled from canonical domain entities. |
| **Event Contracts & Ingestion** | Event Bus / Kafka (Module 09) | **Consumer**. Ingests canonical `EventEnvelope<?>` records without mutating upstream producer events. |

---

## 3. Independent Service Runtime & Build Verification

The Notification Service is located at `services/hyrrapp-notification-service` and verified as a genuinely independently buildable and deployable Spring Boot application:

1. **Independent Maven Artifact**:
   - `groupId`: `com.hyrrapp.services`
   - `artifactId`: `hyrrapp-notification-service`
   - `packaging`: `jar` (packaged with `spring-boot-maven-plugin`).
2. **Dedicated Application Entry Point**:
   - `com.hyrrapp.notification.NotificationServiceApplication.java`
   - Configured on independent port `8082` (configurable via `NOTIFICATION_SERVICE_PORT`).
3. **Dedicated Isolated Persistence**:
   - Isolated PostgreSQL / H2 test datasource (`jdbc:h2:mem:notification_test_db` / `notification_db`).
   - Owns private schema tables: `notifications`, `notification_preferences`, `notification_events`, `notification_delivery_records`, `webhook_deliveries`, `notification_consumer_inbox`.
   - **Zero PostgreSQL port 5432 cross-contamination or monolithic entity coupling** (verified by `NotificationServiceArchitectureTest`).
4. **Health & Observability Probes**:
   - Actuator `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness` exposed on management port.
5. **Gateway Route Alignment**:
   - `hyrrapp-gateway` (`GatewayRouteRegistry`) dynamically routes `/api/notifications/**`, `/api/v1/notifications/**`, and `/api/notification-preferences/**` to `notification` upstream when `cutoverNotification=true`.

---

## 4. Multi-Channel Intent Architecture

HirrApp formalizes multi-channel support by separating **channel intent** from **transport execution**:

```
+-----------------------------------------------------------------------------------+
|                           Notification Request                                    |
|   - Recipient: userId = 2001, email = "candidate@example.com"                     |
|   - Category: APPLICATION_STATUS_CHANGED                                          |
|   - Channel Intent: [IN_APP, EMAIL]                                               |
|   - Lifecycle Status: ACCEPTED                                                    |
+-----------------------------------------+-----------------------------------------+
                                          |
                       +------------------+------------------+
                       |                                     |
                       v                                     v
         +---------------------------+         +---------------------------+
         | Channel: IN_APP           |         | Channel: EMAIL            |
         | - State: COMPLETED        |         | - State: PROCESSING       |
         | - Target: User Inbox      |         | - Provider: SMTP / SES    |
         | - Operational: YES        |         | - Operational: YES        |
         +---------------------------+         +---------------------------+
```

### Channel Operational Status

| Channel | Operational Status | Implemented In | Roadmap Horizon |
| :--- | :---: | :--- | :--- |
| **`IN_APP`** | **Operational** | Module 11 (`NotificationServiceImpl`) | Immediate (Inbox persistence, read/unread counters) |
| **`EMAIL`** | **Operational** | Module 11 (`EmailNotificationService`) | Transactional email dispatch, HTML sanitization |
| **`WEBSOCKET`** | **Operational** | Module 11 (`RealtimeNotificationService` / STOMP) | Live browser push & unread counter updates |
| **`WEBHOOK`** | **Operational** | Module 11 (`NotificationDeliveryService`) | Enterprise partner event dispatch |
| **`SMS`** | *Planned* | Domain Enum & Schema Reserved | Module 22 (Mobile Messaging Provider Integration) |
| **`PUSH`** | *Planned* | Domain Enum & Schema Reserved | Module 25 (Browser Push & FCM Infrastructure) |

---

## 5. Security & Tenant Isolation

1. **Service-to-Service (S2S) Authentication**:
   - Inbound internal requests (`/internal/notifications/**`) require verified `X-Internal-Service-Key` matching `hyrrapp.services.internal-service-key`.
   - Workload caller allowlist validation via `InternalServiceSecurityFilter`.
   - Granular RBAC matrix evaluation via `InternalServiceAuthorizer`.
2. **User Ingress Authentication**:
   - Inbound public requests (`/api/notifications/**`) require validated Bearer JWT signed by `hyrrapp-identity-service`.
   - Principal resolved as `NotificationPrincipal` (`userId`, `email`, `role`).
3. **Cross-Tenant & Cross-User Isolation**:
   - Notification retrieval (`/api/notifications/{id}`) strictly checks `findByIdAndUserId(id, userId)`. A request by User B for User A's notification returns `404 Not Found`.
   - Multi-tenant event processing captures `tenantId` from `EventEnvelope` and scopes internal notification storage.

