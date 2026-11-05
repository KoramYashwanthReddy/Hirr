# Module 09 — Authoritative Event Catalog & Domain Ownership

## 1. Domain Event Catalog Overview

The HirrApp event-driven communication foundation is governed by the canonical **Domain Event Catalog** ([`DomainEventCatalog.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/event/catalog/DomainEventCatalog.java)). Every event represents an immutable domain business fact that has already occurred within an authoritative service boundary.

---

## 2. Canonical Domain Events (Implemented & Active)

| Event Type | Version | Owner | Producer | Consumer(s) | Trigger / Business Meaning | Tenant Scope | Sensitivity | Delivery Requirements |
| :--- | :---: | :--- | :--- | :--- | :--- | :---: | :--- | :--- |
| **`job.published`** | `1.0.0` (v1) | Job Domain Team | `hyrrapp-job-service` | `hyrrapp-application-service`, `hyrrapp-notification-service`, `hyrrapp-billing-service` | Job posting transitions to ACTIVE/PUBLISHED state, binding the active dynamic form version. | Company (Tenant) | `INTERNAL` | At-least-once, Partition Key: `jobId`, 7-day retention |
| **`job.form.version.published`** | `1.0.0` (v1) | Dynamic Form Engine Team | `hyrrapp-job-service` | `hyrrapp-application-service` | A new immutable version of a custom dynamic application form is published and locked. | Company (Tenant) | `INTERNAL` | At-least-once, Partition Key: `formId`, 7-day retention |
| **`application.submitted`** | `1.0.0` (v1) | Application Pipeline Team | `hyrrapp-application-service` | `hyrrapp-notification-service`, `hyrrapp-interview-service` | Candidate submits an application referencing an immutable formVersionId snapshot. | Company (Tenant) | `CONFIDENTIAL_PII` | At-least-once, Partition Key: `applicationId`, 7-day retention |
| **`application.stage.changed`** | `1.0.0` (v1) | Application Pipeline Team | `hyrrapp-application-service` | `hyrrapp-notification-service`, `hyrrapp-interview-service` | Candidate application advances to a new pipeline stage (SCREENING, INTERVIEW, OFFER, REJECTED). | Company (Tenant) | `INTERNAL` | At-least-once, Partition Key: `applicationId`, 7-day retention |
| **`interview.scheduled`** | `1.0.0` (v1) | Interview Operations Team | `hyrrapp-interview-service` | `hyrrapp-application-service`, `hyrrapp-notification-service` | An interview round is scheduled with candidate and interviewers, allocating time slots. | Company (Tenant) | `CONFIDENTIAL_PII` | At-least-once, Partition Key: `interviewId`, 7-day retention |
| **`company.verified`** | `1.0.0` (v1) | Company Tenancy Team | `hyrrapp-company-service` | `hyrrapp-billing-service`, `hyrrapp-job-service` | Company workspace domain and verification documents are reviewed and approved. | Company (Tenant) | `INTERNAL` | At-least-once, Partition Key: `companyId`, 7-day retention |
| **`subscription.activated`**| `1.0.0` (v1) | Billing & Monetization Team | `hyrrapp-billing-service` | `hyrrapp-company-service`, `hyrrapp-job-service` | Payment webhook confirmation activates workspace plan quotas and premium features. | Company (Tenant) | `INTERNAL` | At-least-once, Partition Key: `subscriptionId`, 7-day retention |
| **`user.registered`** | `1.0.0` (v1) | Identity & Auth Team | `hyrrapp-identity-service` | `hyrrapp-notification-service`, `hyrrapp-company-service` | New user registers an account on the platform; triggers welcome notifications and onboarding. | Global / Tenant | `CONFIDENTIAL_PII` | At-least-once, Partition Key: `userId`, 7-day retention |
| **`notification.dispatched`**| `1.0.0` (v1) | Notification Services Team | `hyrrapp-notification-service` | `hyrrapp-analytics-service` | Email, SMS, or in-app notification successfully handed off to external delivery provider. | Company (Tenant) | `INTERNAL` | At-least-once, Partition Key: `notificationId`, 7-day retention |

---

## 3. Deprecated & Legacy Compatibility Events

| Event Type | Version | Status | Migration & Coexistence Policy | Replacement Event |
| :--- | :---: | :---: | :--- | :--- |
| **`job.posted`** | `0.9.0` | **`DEPRECATED`** | Maintained for legacy monolithic listeners. Producer emits canonical `job.published` in parallel during transitional coexistence. | `job.published` |

---

## 4. Planned Events (Roadmap Candidates — Not Yet Active)

| Event Type | Intended Owner | Proposed Producer | Proposed Consumer(s) | Target Milestone |
| :--- | :--- | :--- | :--- | :--- |
| **`candidate.offer.accepted`** | Hiring & Offer Team | `hyrrapp-recruitment-service` | `hyrrapp-billing-service`, `hyrrapp-notification-service` | Module 22 (Recruitment Pipeline Extraction) |
| **`candidate.offer.declined`** | Hiring & Offer Team | `hyrrapp-recruitment-service` | `hyrrapp-notification-service`, `hyrrapp-analytics-service` | Module 22 (Recruitment Pipeline Extraction) |

---

## 5. Domain Ownership & Governance Rules

1. **Sole Producer Principle**: Each canonical domain event has exactly **one** authoritative owning service. Only `hyrrapp-job-service` is permitted to publish `job.published`; other services cannot spoof or publish this event.
2. **Read-Only Consumers**: Consumers must never treat event payloads as editable entities or write directly back into the producer's database tables. All domain mutations must be requested via authenticated API commands or subsequent domain events.
3. **Partition Key Integrity**: Every primary event must specify a non-empty `partitionKey` (e.g. `jobId`, `applicationId`) to ensure strict partition-level FIFO ordering within Kafka topics.

