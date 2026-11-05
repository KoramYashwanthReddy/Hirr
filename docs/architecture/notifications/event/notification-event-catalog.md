# HirrApp Notification & Email Microservices — Event Catalog

**Document Reference:** `docs/architecture/notification-event-catalog.md`  
**Module:** Module 09 — Event-Driven Architecture, Message Broker Integration & Event Contract Governance  
**Status:** Approved & Implemented  
**Date:** October 31, 2026  
**Audience:** Integration Architects, Domain Engineers, Product Teams  

---

## 1. Overview

This catalog enumerates all domain events consumed by `hyrrapp-notification-service` to generate user notifications, transactional emails, and real-time push alerts.

---

## 2. In-Scope Domain Events

| Event Type Identifier | Owning Domain | Producing Service | Consuming Service | Schema Version | Notification Type Generated | Delivery Priority |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `user.registered` | Identity | `hyrrapp-identity-service` | `hyrrapp-notification-service` | `v1` | `WELCOME` | NORMAL |
| `user.password_reset_requested` | Identity | `hyrrapp-identity-service` | `hyrrapp-notification-service` | `v1` | `PASSWORD_RESET` | URGENT |
| `application.submitted` | Application | `hyrrapp-application-service`| `hyrrapp-notification-service` | `v1` | `APPLICATION_CREATED` | HIGH |
| `application.status_changed` | Application | `hyrrapp-application-service`| `hyrrapp-notification-service` | `v1` | `APPLICATION_STATUS_CHANGED` | HIGH |
| `interview.scheduled` | Interview | `hyrrapp-interview-service` | `hyrrapp-notification-service` | `v1` | `INTERVIEW_CREATED` | HIGH |
| `interview.rescheduled` | Interview | `hyrrapp-interview-service` | `hyrrapp-notification-service` | `v1` | `INTERVIEW_UPDATED` | HIGH |
| `interview.cancelled` | Interview | `hyrrapp-interview-service` | `hyrrapp-notification-service` | `v1` | `INTERVIEW_CANCELLED` | URGENT |
| `calendar.reminder_due` | Calendar | `hyrrapp-monolith` | `hyrrapp-notification-service` | `v1` | `CALENDAR_REMINDER` | URGENT |
| `billing.payment_completed` | Billing | `hyrrapp-billing-service` | `hyrrapp-notification-service` | `v1` | `BILLING_INVOICE_PAID` | NORMAL |
| `billing.subscription_cancelled` | Billing | `hyrrapp-billing-service` | `hyrrapp-notification-service` | `v1` | `BILLING_SUBSCRIPTION_CANCELLED`| HIGH |
| `job.published` | Jobs | `hyrrapp-jobs-service` | `hyrrapp-notification-service` | `v1` | `JOB_ALERT` | NORMAL |
| `notification.dispatched` | Notification | `hyrrapp-notification-service`| Realtime UI / Analytics | `v1` | N/A (Egress Event) | NORMAL |

---

## 3. Synthetic Event Payload Examples

### 3.1 `interview.scheduled` (Version 1)
```json
{
  "eventId": "evt-7f1a9b23-64c8-47bc-a521-8899aabbcc01",
  "eventType": "interview.scheduled",
  "eventVersion": 1,
  "occurredAt": "2026-10-31T12:00:00Z",
  "producer": "hyrrapp-interview-service",
  "correlationId": "c-trace-9912",
  "causationId": null,
  "tenantId": 100,
  "payload": {
    "interviewId": 405,
    "candidateId": 301,
    "userEmail": "candidate301@example.com",
    "jobTitle": "Principal Distributed Systems Engineer",
    "companyName": "Acme Global Tech",
    "scheduledTime": "2026-11-04T14:30:00Z",
    "meetingLink": "https://meet.hyrrapp.com/int-405"
  }
}
```

### 3.2 `application.status_changed` (Version 1)
```json
{
  "eventId": "evt-8a2b3c4d-5e6f-7a8b-9c0d-1e2f3a4b5c6d",
  "eventType": "application.status_changed",
  "eventVersion": 1,
  "occurredAt": "2026-10-31T12:05:00Z",
  "producer": "hyrrapp-application-service",
  "correlationId": "c-trace-9913",
  "causationId": "evt-app-submit-001",
  "tenantId": 100,
  "payload": {
    "applicationId": 812,
    "candidateId": 301,
    "userEmail": "candidate301@example.com",
    "jobTitle": "Senior Java Architect",
    "previousStatus": "REVIEWING",
    "newStatus": "SHORTLISTED"
  }
}
```

