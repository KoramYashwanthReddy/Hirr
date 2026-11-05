# Notification & Email Microservices Dependency Map

**Document Reference:** `HIRR-NOTIF-MOD-02-DEPMAP`  
**Module Identifier:** `Module 02` (Fixed 50-Module Roadmap)  
**Target Ecosystem:** Notification Service, Gateway, Upstream Producers & Shared Infrastructure  
**Author:** Principal Software Architect & Distributed Systems Specialist  
**Date:** October 31, 2026  
**Status:** APPROVED FOR MODULE 02  

---

## 1. Current-State vs. Target-State Dependency Architecture

### 1.1 Current-State Dependency Graph (Split-Brain Monolith Coupling)

```
[Client Web Browser]
         │
         ▼
[API Gateway :8080] ──(cutover=false)──▶ [Monolith Kernel :8080]
                                                  │
         ┌────────────────────────────────────────┼────────────────────────────────────────┐
         ▼                                        ▼                                        ▼
[Application Service]                    [Interview Service]                      [Billing Service]
         │ (In-Process Call)                      │ (In-Process Call)                      │ (In-Process Call)
         ▼                                        ▼                                        ▼
   ┌─────────────────────────────────────────────────────────────────────────────────────────────┐
   │ Monolith com.hyrrapp.modules.notification                                                    │
   │  ├── In-Memory Synchronous NotificationServiceImpl                                          │
   │  └── Direct Relational SQL INSERT into Shared Monolith DB (notifications table)             │
   └─────────────────────────────────────────────────────────────────────────────────────────────┘
                                                  │
                                                  ▼
                                    [Physical Foreign Key Join]
                                                  ▼
                                    [PUBLIC.USERS Table in Monolith]

[Standalone Microservice :8082] ──▶ [notification_db] (Completely isolated, but receiving NO user traffic!)
```

### 1.2 Target-State Dependency Graph (Decoupled Microservices Architecture)

```
[Client Web Browser]
         │
         ├── REST API Requests (Bearer JWT)
         ├── Server-Sent Events (GET /api/notifications/stream?ticket=...)
         ▼
[HirrApp API Gateway :8080] ──(cutoverNotification=true)──▶ [Hyrrapp Notification Service :8082]
                                                                      │
         ┌────────────────────────────────────────────────────────────┼──────────────────────────────┐
         ▼                                                            ▼                              ▼
[notification_db (PostgreSQL)]                            [Redis Cache & PubSub]             [External Relays]
  ├── notifications                                         ├── Ephemeral SSE Tickets          ├── SMTP Relay
  ├── notification_preferences                              ├── Unread Count Cache             └── SendGrid API
  ├── notification_delivery_records                         └── Distributed Locks (ShedLock)
  ├── notification_inbox_events (Idempotency)
  └── notification_outbox_events (Outbox)

                                  ▲
                                  │ Asynchronous Event Ingestion (Kafka / Consumer Inbox)
                                  │
         ┌────────────────────────┴────────────────────────┬────────────────────────┐
         │                                                 │                        │
[hyrrapp-applications-service]                 [hyrrapp-interview-service]  [hyrrapp-billing-service]
  └── Emits: JobApplicationStatusChangedEvent   └── Emits: InterviewScheduled  └── Emits: SubscriptionDunningEvent
```

---

## 2. Granular Dependency Classification

### 2.1 Synchronous REST Dependencies
- **Inbound (Clients -> Gateway -> Notification Service):**
  - All public user requests (`/api/notifications/**`, `/api/notification-preferences/**`) terminate at Gateway and forward over HTTP to `http://notification-service:8082`.
  - Authenticated via stateless JWT validation at Gateway (`NotificationPrincipal` claim propagation).
- **Outbound (Notification Service -> External Providers):**
  - SMTP Relay (`smtp.sendgrid.net` or corporate SMTP): Outbound TCP 587/465 with TLS.
  - SendGrid REST API: HTTPS `api.sendgrid.com` with API Bearer token.
  - Browser Push Gateways: HTTPS to Mozilla Autopush / Google FCM with VAPID crypto signatures.

### 2.2 Asynchronous Event Dependencies
- **Producers (Upstream Services):**
  - `hyrrapp-identity-service`: `UserRegisteredEvent`, `PasswordResetRequestedEvent`.
  - `hyrrapp-applications-service`: `JobApplicationSubmittedEvent`, `ApplicationStatusChangedEvent`.
  - `hyrrapp-interview-service`: `InterviewScheduledEvent`, `InterviewCancelledEvent`.
  - `hyrrapp-billing-service`: `PaymentFailedEvent`, `SubscriptionRenewedEvent`.
- **Consumer:**
  - `hyrrapp-notification-service`: Receives events via `NotificationDomainEventConsumer`, checks `notification_inbox_events` for deduplication, and schedules delivery.

### 2.3 Shared Infrastructure Dependencies
- **PostgreSQL Database:** Dedicated logical schema `notification_db`. Zero foreign key constraints pointing to external tables.
- **Redis Cluster:** Shared cluster with isolated key namespace (`hyrrapp:notif:*`).
- **Kafka Cluster:** Consumer groups subscribing to topic `hyrrapp.domain.events`.

---

## 3. Circular Dependency Analysis

A comprehensive scan of Maven dependencies and Spring bean autowirings revealed:
- **Maven Graph:** `services/hyrrapp-notification-service/pom.xml` imports ONLY `hyrrapp-common`. It DOES NOT import `hyrrapp-jobs-service`, `hyrrapp-applications-service`, or `careertrack-backend`.
- **Circular Check:** **ZERO circular dependencies detected** in the microservice reactor graph.
- **Monolith Contrast:** In the monolith, `ApplicationPipelineServiceImpl` injects `NotificationService`, which injects `UserRepository`, which has `@OneToMany` to applications, creating tight relational entanglement.

---

## 4. Independent Deployment Blockers

| Blocker ID | Severity | Description | Remediation Stage |
| :---: | :---: | :--- | :--- |
| **DEP-BLK-01** | CRITICAL | 100 untracked files in `hyrrapp-notification-service` risk loss on checkout. | Module 01 / Immediate Authorization |
| **DEP-BLK-02** | HIGH | Edge Gateway defaults `cutoverNotification=false`. | Module 05 (Gateway Routing) |
| **DEP-BLK-03** | HIGH | Monolith domains perform in-process SQL inserts instead of publishing domain events. | Module 09 (Event Architecture) & Module 36 |
| **DEP-BLK-04** | MEDIUM | Production environment variables for live SMTP/SendGrid credentials must be provisioned. | Module 07 (Config & Secrets) |
