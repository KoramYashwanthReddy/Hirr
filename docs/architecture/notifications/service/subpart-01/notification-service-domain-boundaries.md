# Notification & Email Microservices Domain Boundaries & Service Ownership

**Document Reference:** `HIRR-NOTIF-MOD-02-BOUNDARIES`  
**Module Identifier:** `Module 02` (Fixed 50-Module Roadmap)  
**Target Ecosystem:** Notification Service, Gateway, Monolith Kernel, Auxiliary Satellite Services  
**Audit Context:** Evidence-based Domain Boundary Specification & Ownership Architecture  
**Author:** Principal Software Architect, Senior Java 21 / Spring Boot Microservices Engineer  
**Date:** October 31, 2026  
**Status:** APPROVED FOR MODULE 02  

---

## 1. Architecture Objectives & Domain-Driven Design (DDD) Principles

As HirrApp migrates from a shared monolithic architecture toward autonomous, independently buildable, deployable, and maintainable microservices, establishing strict domain boundaries is paramount. 

### Core Boundary Objectives:
1. **Single Source of Truth (SSOT):** Every domain entity, aggregate, and business rule must be owned exclusively by exactly one service.
2. **Zero Cross-Service Database Access:** Microservices must never read or write directly to another service's database tables. All cross-boundary data access must occur via asynchronous domain events or strongly-typed REST APIs.
3. **Decoupled Identity via Scalar References:** Autonomous services must eliminate direct ORM foreign key relationships (e.g. `@ManyToOne User user`) to external domains, utilizing scalar IDs (`Long userId`, `String tenantId`) to ensure persistence independence.
4. **Asynchronous Event-Driven Ingestion:** Peripheral satellite capabilities (such as notifications and emails) must be driven asynchronously by domain events (Transactional Outbox / Consumer Inbox) rather than synchronous in-process method invocations from upstream business services.

---

## 2. Business Domain Boundaries Across 12 Functional Areas

The HirrApp recruitment platform encompasses 12 functional areas that interact with or compose the notification and communication lifecycle.

```
+---------------------------------------------------------------------------------------------------+
|                                  HIRRAPP DOMAIN BOUNDARY TAXONOMY                                 |
+---------------------------------------------------------------------------------------------------+
| 1. Notification Management & Lifecycle    | Authoritative Owner: hyrrapp-notification-service    |
| 2. Email Delivery & Provider Integration  | Authoritative Owner: hyrrapp-notification-service    |
| 3. Notification Templates & Rendering     | Authoritative Owner: hyrrapp-notification-service    |
| 4. Messaging & Event Transport            | Authoritative Owner: hyrrapp-messaging-service       |
| 5. Background Scheduling & Retries        | Authoritative Owner: hyrrapp-notification-service    |
| 6. User Preferences & Delivery Policies   | Authoritative Owner: hyrrapp-notification-service    |
| 7. Subscriptions & Entitlement Validation | Authoritative Owner: hyrrapp-billing-service         |
| 8. Authentication & Identity Lifecycle    | Authoritative Owner: hyrrapp-identity-service        |
| 9. Calendar & Interview Scheduling Events | Authoritative Owner: hyrrapp-interview-service       |
| 10. Recruitment & Application Workflows   | Authoritative Owner: hyrrapp-applications-service    |
| 11. Administrative Notification Ops       | Authoritative Owner: hyrrapp-notification-service    |
| 12. Observability & Delivery Audit Logs   | Authoritative Owner: hyrrapp-governance-service      |
+---------------------------------------------------------------------------------------------------+
```

### Detailed Functional Area Breakdown

#### 1. Notification Management & Lifecycle
- **Core Responsibility:** State machine governance for in-app notifications (`UNREAD`, `READ`, `ARCHIVED`), multi-channel fanout, recipient unread counts, and user inbox management.
- **Data Owned:** `notifications` table, `notification_delivery_records` table.
- **Operations Exposed:** `GET /api/notifications`, `PATCH /api/notifications/{id}/read`, `GET /api/notifications/unread-count`.
- **Authoritative Owner:** `hyrrapp-notification-service`.

#### 2. Email Delivery & Provider Integration
- **Core Responsibility:** Multi-provider email dispatch (SMTP, SendGrid, Mock), circuit-breaker failover, provider webhook ingestion, bounce and spam complaint suppression.
- **Data Owned:** `email_recipient_suppressions`, `email_delivery_webhook_events`.
- **Operations Exposed:** `POST /api/notifications/webhook/{provider}`, `POST /internal/v1/notifications/dispatch`.
- **Authoritative Owner:** `hyrrapp-notification-service`.

#### 3. Notification Templates & Rendering
- **Core Responsibility:** Super-Admin Email Template Studio, responsive email design tokens, FreeMarker/Thymeleaf variable contract validation, template versioning (`DRAFT`, `PUBLISHED`, `ARCHIVED`).
- **Data Owned:** `email_studio_templates`, `email_studio_template_versions`, `email_studio_audit_events`.
- **Operations Exposed:** `POST /api/admin/email-templates/preview`, `POST /api/admin/email-templates/{id}/publish`.
- **Authoritative Owner:** `hyrrapp-notification-service`.

#### 4. Messaging & Event Transport
- **Core Responsibility:** Shared Kafka topic topologies, schema registry governance, dead-letter topics, and broker connection security.
- **Data Owned:** Kafka broker cluster configuration, topic ACLs.
- **Authoritative Owner:** `hyrrapp-messaging-service`.

#### 5. Background Scheduling & Retries
- **Core Responsibility:** Timezone-aware digest dispatch, exponential backoff delivery retry sweeper, stale lock reclaimer, and retention cleanup.
- **Data Owned:** Distributed scheduler lock records, job attempt counters.
- **Authoritative Owner:** `hyrrapp-notification-service` (internal engine).

#### 6. User Preferences & Quiet Hours Policies
- **Core Responsibility:** User quiet hours start/end times, IANA timezone conversions, per-channel opt-in/opt-out (Email, SMS, Push, In-App), urgent security alert bypass rules.
- **Data Owned:** `notification_preferences`.
- **Operations Exposed:** `GET /api/notification-preferences`, `PUT /api/notification-preferences`.
- **Authoritative Owner:** `hyrrapp-notification-service`.

#### 7. Subscriptions & Entitlements Integration
- **Core Responsibility:** Evaluating company subscription tiers (Free, Pro, Enterprise) to determine premium notification feature eligibility (e.g. customized sender branding, high-frequency SMS, candidate automated messaging limits).
- **Data Owned:** `company_subscriptions`, `subscription_plans`, `subscription_features`.
- **Authoritative Owner:** `hyrrapp-billing-service`.
- **Boundary Interaction:** Notification service queries billing entitlements via cached HTTP REST or subscribes to `CompanySubscriptionTierChangedEvent`.

#### 8. Authentication & Identity
- **Core Responsibility:** Password hashes, user registration, JWT token generation, MFA codes, account lockouts.
- **Data Owned:** `users`, `user_credentials`, `roles`.
- **Authoritative Owner:** `hyrrapp-identity-service` (currently shared with monolith).
- **Boundary Interaction:** Publishes `UserRegisteredEvent`, `PasswordResetRequestedEvent`. Notification service consumes events and renders localized transactional emails.

#### 9. Calendar & Interview Scheduling
- **Core Responsibility:** Interview rounds, interviewer availability, candidate confirmations, calendar ICS attachments.
- **Data Owned:** `interviews`, `interview_slots`, `calendar_reminders`.
- **Authoritative Owner:** `hyrrapp-interview-service`.
- **Boundary Interaction:** Publishes `InterviewScheduledEvent`, `InterviewReminderDueEvent`. Must NOT execute direct SQL inserts into notification tables.

#### 10. Recruitment & Job Application Workflows
- **Core Responsibility:** Candidate job submissions, hiring pipeline stages (Screening, Interview, Offer, Rejected), job offer approvals.
- **Data Owned:** `job_applications`, `application_pipeline_history`, `job_offers`.
- **Authoritative Owner:** `hyrrapp-applications-service`.
- **Boundary Interaction:** Emits `JobApplicationSubmittedEvent`, `ApplicationStatusChangedEvent`.

#### 11. Administrative Notification Operations
- **Core Responsibility:** Super-Admin operational dashboard, delivery failure audit search, dead-letter queue inspection and replay.
- **Data Owned:** Delivery audit metrics and logs.
- **Operations Exposed:** `GET /api/admin/notification-deliveries`, `POST /api/admin/background-jobs/dead-letter/{id}/replay`.
- **Authoritative Owner:** `hyrrapp-notification-service`.

#### 12. Observability & Delivery Audit Logs
- **Core Responsibility:** Centralized OpenTelemetry distributed tracing, delivery latency metrics, Prometheus scraping, SIEM security alerts.
- **Authoritative Owner:** `hyrrapp-governance-service`.

---

## 3. Explicit Out-of-Scope Responsibilities for Notification Service

To prevent domain bloat and maintain architectural cohesion, `hyrrapp-notification-service` explicitly DOES NOT OWN:
- **User Identity & Passwords:** Does NOT store passwords or manage user authentication. Receives verified JWTs from API Gateway.
- **Subscription Billing Logic:** Does NOT calculate subscription fees or process credit card payments.
- **Recruitment Pipeline Status Changes:** Does NOT determine whether a candidate is hired or rejected.
- **Calendar Event Management:** Does NOT book interview rooms or sync external Google/Outlook calendars.

---

## 4. Confirmed Boundary Violations in the Current Implementation

Forensic inspection of the working tree confirmed 4 critical boundary violations:

| Violation ID | Boundary Affected | Observed Violation | Evidence in Repository |
| :---: | :--- | :--- | :--- |
| **VIOL-01** | Monolith Kernel -> Notification DB | Monolith domains directly call `NotificationService` in-process to insert notification rows. | 76 classes in `src/main/java` import `NotificationService` or `NotificationRepository`. |
| **VIOL-02** | Monolith Notification -> Identity DB | Monolith `Notification` entity has physical `@ManyToOne` foreign key to `User`. | `src/main/java/com/hyrrapp/modules/notification/entity/Notification.java#L35` (`private User user;`). |
| **VIOL-03** | Calendar -> User DB Teardown | Monolith test teardown deletes `users` while `calendar_reminders` rows retain foreign keys. | `NotificationDeliveryWorkflowIntegrationTest` fails with `Referential integrity constraint violation`. |
| **VIOL-04** | Edge Gateway -> Split-Brain Route | Edge Gateway defaults `cutoverNotification=false`, directing API traffic to monolith instead of microservice. | `GatewayProperties.java#L14` (`cutoverNotification = false;`). |
