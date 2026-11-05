# Notification Contract Deprecation Registry & Migration Catalog

## 1. Deprecation Registry Overview

The Notification Contract Registry tracks all versioned and unversioned REST API routes and asynchronous messaging event schemas. This registry powers both runtime HTTP deprecation interceptors and administrative governance dashboards.

Registry Implementation:
- Class: `com.hyrrapp.notification.contract.NotificationContractRegistry`
- Metadata Model: `com.hyrrapp.notification.contract.ContractMetadata`
- Lifecycle States: `ACTIVE`, `DEPRECATED`, `SUNSET_SCHEDULED`, `RETIRED`

---

## 2. Active Deprecation Inventory (Legacy Routes)

| Contract ID | Type | Route / Event | Status | Introduced | Sunset Date | Successor Target | RFC 8594 Header |
|:---|:---|:---|:---|:---|:---|:---|:---|
| `legacy-notifications-list` | `REST_API` | `GET /api/notifications` | `DEPRECATED` | v0.9 | 2026-12-31T23:59:59Z | `/api/v1/notifications` | `Deprecation: true` |
| `legacy-notifications-unread` | `REST_API` | `GET /api/notifications/unread` | `DEPRECATED` | v0.9 | 2026-12-31T23:59:59Z | `/api/v1/notifications/unread` | `Deprecation: true` |
| `legacy-notifications-count` | `REST_API` | `GET /api/notifications/unread-count`| `DEPRECATED` | v0.9 | 2026-12-31T23:59:59Z | `/api/v1/notifications/unread-count` | `Deprecation: true` |
| `legacy-notifications-read` | `REST_API` | `PUT /api/notifications/{id}/read` | `DEPRECATED` | v0.9 | 2026-12-31T23:59:59Z | `/api/v1/notifications/{id}/read` | `Deprecation: true` |
| `legacy-notifications-read-all`| `REST_API` | `PUT /api/notifications/read-all` | `DEPRECATED` | v0.9 | 2026-12-31T23:59:59Z | `/api/v1/notifications/read-all` | `Deprecation: true` |

---

## 3. Canonical Active Contracts (Modern v1 Baseline)

| Contract ID | Type | Route / Event | Status | Version | Documentation Link |
|:---|:---|:---|:---|:---|:---|
| `v1-notifications-list` | `REST_API` | `GET /api/v1/notifications` | `ACTIVE` | 1.0.0 | `/api-docs#tag/notifications` |
| `v1-notifications-unread-count` | `REST_API` | `GET /api/v1/notifications/unread-count` | `ACTIVE` | 1.0.0 | `/api-docs#tag/notifications` |
| `v1-notifications-read-patch` | `REST_API` | `PATCH /api/v1/notifications/{id}/read` | `ACTIVE` | 1.0.0 | `/api-docs#tag/notifications` |
| `v1-notifications-unread-patch` | `REST_API` | `PATCH /api/v1/notifications/{id}/unread` | `ACTIVE` | 1.0.0 | `/api-docs#tag/notifications` |
| `event-notification-requested` | `EVENT_SCHEMA` | `notification.requested` | `ACTIVE` | 1.0.0 | `schemas/notification-requested.v1.json` |
| `event-subscription-tier-changed`| `EVENT_SCHEMA` | `subscription.tier.changed` | `ACTIVE` | 1.0.0 | `schemas/subscription-tier-changed.v1.json` |

---

## 4. Tenant Client Migration Guide

To upgrade external integrations and front-end SPAs from legacy routes to canonical v1 routes:

### Step 1: Endpoint URL Substitution
Replace base paths in client HTTP configuration:
- Old: `https://api.hyrrapp.com/api/notifications`
- New: `https://api.hyrrapp.com/api/v1/notifications`

### Step 2: HTTP Verb Alignment for State Mutations
- Old: `PUT /api/notifications/{id}/read`
- New: `PATCH /api/v1/notifications/{id}/read` (or `POST /api/v1/notifications/{id}/read`)
- For unmarking: `PATCH /api/v1/notifications/{id}/unread`

### Step 3: Monitoring RFC 8594 Telemetry
Client API gateways and developer monitors should alert whenever HTTP response headers contain `Deprecation: true`. This allows automated reporting of deprecated API usage before the announced sunset deadline (`Wed, 31 Dec 2026 23:59:59 GMT`).

