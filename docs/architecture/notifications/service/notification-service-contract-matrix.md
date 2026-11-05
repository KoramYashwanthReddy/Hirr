# Notification & Email Microservices Contract Matrix

**Document Reference:** `HIRR-NOTIF-MOD-02-CONTRACTS`  
**Module Identifier:** `Module 02` (Fixed 50-Module Roadmap)  
**Target Ecosystem:** REST API Endpoints, Domain Events & Message Broker Contracts  
**Author:** API Integration Engineer & Senior Backend Architect  
**Date:** October 31, 2026  
**Status:** APPROVED FOR MODULE 02  

---

## 1. Synchronous REST API Contracts

| Endpoint Path | HTTP Method | Producer / Caller | Consumer / Provider | Payload / Contract | Auth & Security | Reliability & Idempotency | Contract Status |
| :--- | :---: | :--- | :--- | :--- | :--- | :--- | :---: |
| `/api/notifications` | `GET` | Client Frontend | `notification-service` | Query params: `page`, `size`, `unreadOnly`. Returns `Page<NotificationResponse>` | User Bearer JWT | Read-only; cached unread count | **CONFIRMED** |
| `/api/notifications/unread-count` | `GET` | Client Frontend | `notification-service` | Returns `UnreadNotificationCountResponse` (`{ count: 5 }`) | User Bearer JWT | Redis cached (300s TTL) | **CONFIRMED** |
| `/api/notifications/{id}/read` | `PATCH` | Client Frontend | `notification-service` | Path variable `id`. Returns updated `NotificationResponse` | User Bearer JWT (Owner only) | Idempotent state update | **CONFIRMED** |
| `/api/notifications/stream-ticket`| `POST` | Client Frontend | `notification-service` | Returns `{ ticket: "uuid-v4", expiresInSeconds: 60 }` | User Bearer JWT | Single-use ephemeral ticket | **CONFIRMED** |
| `/api/notifications/stream` | `GET` | Client Frontend | `notification-service` | Query param `ticket`. Server-Sent Events stream | Ephemeral Ticket Validation | Heartbeats every 30s; `Last-Event-ID` | **CONFIRMED** |
| `/api/notification-preferences` | `GET` | Client Frontend | `notification-service` | Returns `NotificationPreferenceResponse` | User Bearer JWT | User-scoped preference retrieval | **CONFIRMED** |
| `/api/notification-preferences` | `PUT` | Client Frontend | `notification-service` | Body: `UpdateNotificationPreferenceRequest` | User Bearer JWT | Idempotent update | **CONFIRMED** |
| `/api/notifications/push/subscribe`| `POST` | Client Frontend | `notification-service` | Body: `{ endpoint, keys: { p256dh, auth } }` | User Bearer JWT | Unique index on endpoint | **CONFIRMED** |
| `/internal/v1/notifications/dispatch`| `POST` | Upstream Microservices | `notification-service` | Body: `NotificationDispatchRequest` | `X-Internal-Service-Key` Header | Required `idempotencyKey` | **CONFIRMED** |
| `/api/admin/notification-deliveries`| `GET` | Admin Frontend | `notification-service` | Query params: `status`, `page`, `size` | `ADMIN`, `SUPER_ADMIN` Role | Audit log inspection | **CONFIRMED** |
| `/api/admin/background-jobs/dead-letter/{id}/replay`| `POST` | SRE Console | `notification-service` | Path variable `id` | `SUPER_ADMIN` Role | Re-queues job for execution | **CONFIRMED** |

---

## 2. Asynchronous Domain Event Contracts

| Event Name | Producer Service | Consumer Service | Payload Fields | Delivery Mechanism | Idempotency Key | Contract Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :---: |
| `UserRegisteredEvent` | `identity-service` | `notification-service` | `userId`, `email`, `fullName`, `verificationToken` | Kafka / Redis PubSub | `eventId` (UUID) | **CONFIRMED** |
| `PasswordResetRequestedEvent` | `identity-service` | `notification-service` | `userId`, `email`, `resetToken`, `expiryTimestamp` | Kafka / Redis PubSub | `eventId` (UUID) | **CONFIRMED** |
| `JobApplicationSubmittedEvent` | `applications-service`| `notification-service` | `applicationId`, `jobId`, `candidateId`, `companyId` | Kafka / Redis PubSub | `eventId` (UUID) | **PROPOSED (M09/M36)** |
| `ApplicationStatusChangedEvent`| `applications-service`| `notification-service` | `applicationId`, `candidateId`, `oldStatus`, `newStatus`| Kafka / Redis PubSub | `eventId` (UUID) | **PROPOSED (M09/M36)** |
| `InterviewScheduledEvent` | `interview-service` | `notification-service` | `interviewId`, `candidateId`, `interviewerId`, `startUtc`| Kafka / Redis PubSub | `eventId` (UUID) | **PROPOSED (M09/M36)** |
| `SubscriptionDunningEvent` | `billing-service` | `notification-service` | `companyId`, `billingEmail`, `attemptCount`, `invoiceId` | Kafka / Redis PubSub | `eventId` (UUID) | **CONFIRMED (M29)** |
