# Module 41: Notification Contract Baseline & Architecture Review

## 1. Executive Summary
This document establishes the official contract baseline for the **HirrApp Notification & Email Microservices** architecture as part of **Module 41 — API and Event Contract Evolution, Compatibility & Deprecation Governance**.

As microservice architectures evolve across distributed domains (Notification, Billing, Gateway, Identity), changes in REST request/response contracts and asynchronous event messaging payloads represent the single highest risk for breaking cross-service integrations and tenant client workflows. This baseline documents the canonical contracts, protocol standards, tenant isolation guarantees, and backward compatibility mechanisms active across the HirrApp Notification service.

---

## 2. Inventory of Canonical REST API Endpoints

The HirrApp Notification Service exposes REST APIs adhering to the `/api/v1` URL path versioning scheme. All legacy unversioned endpoints under `/api/notifications/**` remain active as deprecated backward-compatible aliases.

| HTTP Method | Route | Lifecycle Status | Successor / Canonical Route | Deprecation Headers Emitted | Tenant Context | Purpose |
|:---|:---|:---|:---|:---|:---|:---|
| `GET` | `/api/v1/notifications` | `ACTIVE` | Canonical | No | Header / JWT Tenant | Paginated user notifications |
| `GET` | `/api/notifications` | `DEPRECATED` | `/api/v1/notifications` | `Deprecation`, `Sunset`, `Link` | Header / JWT Tenant | Legacy paginated notifications |
| `GET` | `/api/v1/notifications/unread` | `ACTIVE` | Canonical | No | Header / JWT Tenant | Unread notification query |
| `GET` | `/api/notifications/unread` | `DEPRECATED` | `/api/v1/notifications/unread` | `Deprecation`, `Sunset`, `Link` | Header / JWT Tenant | Legacy unread query |
| `GET` | `/api/v1/notifications/unread-count` | `ACTIVE` | Canonical | No | Header / JWT Tenant | Aggregated unread count |
| `GET` | `/api/notifications/unread-count` | `DEPRECATED` | `/api/v1/notifications/unread-count` | `Deprecation`, `Sunset`, `Link` | Header / JWT Tenant | Legacy unread count |
| `GET` | `/api/v1/notifications/{id}` | `ACTIVE` | Canonical | No | Header / JWT Tenant | Single notification detail |
| `GET` | `/api/notifications/{id}` | `DEPRECATED` | `/api/v1/notifications/{id}` | `Deprecation`, `Sunset`, `Link` | Header / JWT Tenant | Legacy single notification detail |
| `PATCH` | `/api/v1/notifications/{id}/read` | `ACTIVE` | Canonical | No | Header / JWT Tenant | Mark notification as read |
| `PUT` | `/api/notifications/{id}/read` | `DEPRECATED` | `/api/v1/notifications/{id}/read` | `Deprecation`, `Sunset`, `Link` | Header / JWT Tenant | Legacy mark notification as read |
| `PATCH` | `/api/v1/notifications/{id}/unread`| `ACTIVE` | Canonical | No | Header / JWT Tenant | Mark notification as unread |
| `PATCH` | `/api/v1/notifications/read-all` | `ACTIVE` | Canonical | No | Header / JWT Tenant | Bulk mark all as read |
| `GET` | `/api/v1/notifications/stream` | `ACTIVE` | Canonical | No | Header / JWT Tenant | SSE real-time stream |
| `POST` | `/api/v1/notifications` | `ACTIVE` | Canonical | No | Header / JWT Tenant | Create notification command |
| `GET` | `/api/admin/observability/contracts`| `ACTIVE` | Canonical | No | RBAC (`ADMIN`, `SUPERADMIN`) | Contract governance catalog |

---

## 3. Inventory of Asynchronous Event Schemas

Asynchronous inter-service communication utilizes JSON Schemas validated via `json-schema-validator` (Draft 2020-12):

1. **`notification-requested.v1.json`**:
   - Location: `services/hyrrapp-common/src/main/resources/contracts/schemas/notification-requested.v1.json`
   - Schema ID: `https://schema.hyrrapp.internal/contracts/notification-requested.v1.json`
   - Producer: Domain services (Job, Candidate, Billing, System)
   - Consumer: `hyrrapp-notification-service`
   - Required Fields: `eventId`, `eventType`, `schemaVersion`, `tenantId`, `userId`, `type`, `channel`, `priority`, `title`, `body`
   - Extension Model: `metadata` open object supporting backward and forward compatible property addition.

2. **`subscription-tier-changed.v1.json`**:
   - Location: `services/hyrrapp-common/src/main/resources/contracts/schemas/subscription-tier-changed.v1.json`
   - Schema ID: `https://schema.hyrrapp.internal/contracts/subscription-tier-changed.v1.json`
   - Producer: `hyrrapp-billing-service`
   - Consumer: `hyrrapp-notification-service` (`SubscriptionEventListener`)
   - Required Fields: `eventId`, `eventType`, `schemaVersion`, `tenantId`, `userId`, `previousTier`, `currentTier`, `effectiveAt`
   - Extension Model: `features` array and `metadata` map for additive entitlements.

3. **`notification-delivery-attempted.v1.json`**:
   - Schema ID: `https://schema.hyrrapp.internal/contracts/notification-delivery-attempted.v1.json`
   - Producer: `hyrrapp-notification-service` (Delivery Engine)
   - Consumer: Analytics and Audit logging collectors
   - Required Fields: `eventId`, `eventType`, `schemaVersion`, `notificationId`, `channel`, `status`, `attemptTimestamp`

---

## 4. Tenant Isolation and Serialization Guarantees

Every REST interaction and event consumption step adheres to strict tenant isolation:
- `InternalTenantContext.getTenantId()` is populated from authenticated claims and HTTP headers (`X-Tenant-Id`).
- Multi-tenant data segregation is enforced at the JPA / Hibernate query layer, ensuring that versioned queries (`/api/v1/...`) and legacy aliases (`/api/...`) cannot cross tenant partition boundaries.
- Jackson Deserialization is configured with `FAIL_ON_UNKNOWN_PROPERTIES: false` and `@JsonIgnoreProperties(ignoreUnknown = true)` across all command DTOs to ensure forward tolerance when consumers encounter newer fields emitted by evolving producers.

