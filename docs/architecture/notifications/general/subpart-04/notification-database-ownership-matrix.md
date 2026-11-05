# Notification & Email Database Ownership Matrix

**Document Reference:** `HIRR-NOTIF-MOD-04-DATA-OWNERSHIP`  
**Module Identifier:** `Module 04` (Fixed 50-Module Roadmap)  
**Target Ecosystem:** PostgreSQL Schemas, JPA Entities, Tables & Cross-Service Access  
**Author:** Principal Database Architect, PostgreSQL Specialist, Data Integrity Auditor  
**Date:** October 31, 2026  
**Status:** APPROVED FOR MODULE 04  

---

## 1. Executive Summary & Database Ownership Principles

In an autonomous microservices architecture, **services must never share database tables or foreign keys across service boundaries**. Data access must occur strictly via published domain events or authenticated REST APIs.

This matrix documents the verified current-state readers and writers, establishes the authoritative target owner for every persistent table, identifies cross-service ownership conflicts, and specifies the migration path.

---

## 2. Granular Entity & Table Ownership Matrix

| Table Name | JPA Entity Class | Current Readers | Current Writers | Authoritative Target Owner | Access Pattern & Isolation Boundary | Ownership Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :---: |
| `notifications` | `com.hyrrapp.notification.entity.Notification` | Monolith & Microservice | Monolith (in-process) & Microservice | **`hyrrapp-notification-service`** | REST API (`/api/notifications`), SSE Stream | **CONFLICTED (FIX-08)** |
| `notification_preferences` | `com.hyrrapp.notification.entity.NotificationPreference` | Monolith & Microservice | Monolith & Microservice | **`hyrrapp-notification-service`** | REST API (`/api/notification-preferences`) | **CONFLICTED (FIX-08)** |
| `notification_delivery_records` | `com.hyrrapp.notification.entity.NotificationDeliveryRecord` | Microservice Only | Microservice Only | **`hyrrapp-notification-service`** | Internal Admin REST API | **CONFIRMED** |
| `notification_inbox_events` | `com.hyrrapp.notification.entity.NotificationInboxEvent` | Microservice Consumer | Microservice Consumer | **`hyrrapp-notification-service`** | Internal (Idempotency Deduplication) | **CONFIRMED** |
| `notification_outbox_events` | `com.hyrrapp.notification.entity.NotificationOutboxEvent` | Microservice Dispatcher | Microservice Domain | **`hyrrapp-notification-service`** | Transactional Outbox (Kafka Poller) | **CONFIRMED** |
| `email_studio_templates` | `com.hyrrapp.notification.entity.EmailStudioTemplate` | Microservice Studio | Super-Admin UI | **`hyrrapp-notification-service`** | Admin REST API | **CONFIRMED** |
| `email_studio_template_versions` | `com.hyrrapp.notification.entity.EmailStudioTemplateVersion` | Microservice Studio | Super-Admin UI | **`hyrrapp-notification-service`** | Admin REST API | **CONFIRMED** |
| `email_recipient_suppressions` | `com.hyrrapp.notification.entity.EmailRecipientSuppression` | Microservice Delivery | Webhook Controller | **`hyrrapp-notification-service`** | Internal Pre-Dispatch Check | **CONFIRMED** |
| `browser_push_subscriptions` | `com.hyrrapp.notification.entity.BrowserPushSubscription` | Microservice Push | User Browser UI | **`hyrrapp-notification-service`** | REST API (`/api/notifications/push/subscribe`)| **CONFIRMED** |
| `notification_policies` | `com.hyrrapp.notification.entity.NotificationPolicy` | Microservice Policy | Super-Admin UI | **`hyrrapp-notification-service`** | Admin REST API | **CONFIRMED** |
| `calendar_reminders` | `com.hyrrapp.modules.calendar.entity.CalendarReminder` | Calendar Module | Calendar Scheduler | **`hyrrapp-interview-service`** | Domain Event (`InterviewReminderDueEvent`) | **CONFLICTED (FIX-02)** |
| `users` | `com.hyrrapp.modules.auth.entity.User` | Monolith Modules | Identity Controller | **`hyrrapp-identity-service`** | Stateless JWT Claims (`sub`, `email`, `roles`)| **CONFIRMED** |

---

## 3. Confirmed Ownership Conflicts & Remediation

### 3.1 CONFLICT 1: Monolith vs. Microservice Notification Tables (FIX-08)
- **Current State:** Both `PUBLIC.NOTIFICATIONS` (monolith) and `notifications` in `notification_db` (microservice) exist simultaneously. 76 monolith classes directly insert rows into the monolith table.
- **Authoritative Target Owner:** `hyrrapp-notification-service`.
- **Remediation Strategy:** Upstream monolith services must transition to publishing domain events (e.g. `JobApplicationStatusChangedEvent`) via the Transactional Outbox. The microservice ingests these events and creates records in its own database. Monolith direct writes will be decommissioned.

### 3.2 CONFLICT 2: Calendar Reminders Foreign Key Cascade (FIX-02)
- **Current State:** In `com.hyrrapp.modules.calendar.entity.CalendarReminder`, records hold a direct relational foreign key constraint `FKKGNX00MGF9LPNDPYM53FB7L7J` pointing to `PUBLIC.USERS(ID)`.
- **Consequence:** Deleting users during integration test teardown triggers `DataIntegrityViolationException: Referential integrity constraint violation`.
- **Target Architecture:** Reminders must reference users purely via scalar `Long userId`, decoupling them from physical user record lifecycle.

---

## 4. Cross-Service Query Rules

1. **No Distributed Joins:** No service is permitted to execute SQL joins between `notifications` and `users` or `job_applications`.
2. **Asynchronous Read Models:** If another service requires notification state, it must consume `NotificationDeliveredEvent` or query the notification REST API.
