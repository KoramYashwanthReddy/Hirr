# Module 05 — Route Inventory & Service Routing Matrix

> **Module:** 05 — API Gateway, Service Routing, Request Validation & Centralized Entry-Point Security  
> **Date:** 2026-10-30  
> **Status:** VERIFIED (68 Mapped Routes Audited & Tested)  
> **Prerequisites:** Module 02 (Service Ownership Matrix), Module 03 (Build System)

---

## 1. Route Registry Overview

The API Gateway coordinates client traffic across **68 explicitly registered routes** defined in `com.hyrrapp.gateway.GatewayRouteRegistry`. Each route specifies:
- **Route ID:** Unique identifier for telemetry and configuration overrides.
- **Path Pattern:** Ant-style pattern matching with specificity ordering.
- **Default Target:** Transitional downstream destination (typically `core` monolith).
- **Cutover Target:** Extracted microservice destination activated via cutover flags.
- **Authentication Policy:** Public (`authRequired=false`) vs. Protected (`authRequired=true`).
- **Role Restrictions:** Coarse-grained roles allowed at perimeter (`ADMIN`, `SUPER_ADMIN`, `INTERNAL_SERVICE`, or empty for any authenticated user).
- **Rate Limit Tier:** `auth` (10/min), `api` (60/min), `upload` (10/min), `premium_insights` (30/min), `search` (30/min), `verif_submit` (5/min).
- **Timeout Profile:** `FAST_API` (2s), `STANDARD_API` (4s), `COMPLEX_API` (8s), `UPLOAD` (15s), `WEBHOOK` (5s).
- **Body Limit Profile:** `AUTH` (64 KB), `STANDARD` (1 MB), `FORM` (5 MB), `UPLOAD` (10 MB).

---

## 2. Master Route Inventory

### 2.1 Identity, Authentication & User Management

| Route ID | Path Pattern | Default Target | Cutover Target | Auth Req. | Roles Allowed | Rate Tier | Timeout | Body Limit | Status |
|---|---|---|---|---|---|---|---|---|---|
| `auth` | `/api/auth/**` | `core` | `identity` | No | Any | `auth` | `FAST_API` | `AUTH` | ✅ VERIFIED |
| `identity-v1` | `/api/v1/identity/**` | `identity` | `identity` | No | Any | `auth` | `FAST_API` | `AUTH` | ✅ VERIFIED |
| `identity-internal` | `/internal/v1/identity/**` | `identity` | `identity` | Yes | `INTERNAL_SERVICE` | `api` | `FAST_API` | `STANDARD` | ✅ VERIFIED |
| `users` | `/api/users/**` | `core` | `identity` | Yes | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |

---

### 2.2 Candidate Profile & Document Storage

| Route ID | Path Pattern | Default Target | Cutover Target | Auth Req. | Roles Allowed | Rate Tier | Timeout | Body Limit | Status |
|---|---|---|---|---|---|---|---|---|---|
| `profile` | `/api/profile/**` | `core` | `profile` | No | Any | `api` | `STANDARD_API` | `UPLOAD` | ✅ VERIFIED |
| `profile-v1` | `/api/v1/profile/**` | `core` | `profile` | No | Any | `api` | `STANDARD_API` | `UPLOAD` | ✅ VERIFIED |
| `profile-service-v1` | `/api/v1/profile-service/**` | `profile` | `profile` | No | Any | `api` | `STANDARD_API` | `UPLOAD` | ✅ VERIFIED |
| `profile-internal` | `/internal/v1/profile/**` | `profile` | `profile` | Yes | `INTERNAL_SERVICE` | `api` | `FAST_API` | `STANDARD` | ✅ VERIFIED |
| `resumes` | `/api/resumes/**` | `core` | `profile` | Yes | Any | `upload` | `UPLOAD` | `UPLOAD` | ✅ VERIFIED |
| `documents` | `/api/documents/**` | `core` | `profile` | Yes | Any | `upload` | `UPLOAD` | `UPLOAD` | ✅ VERIFIED |
| `files` | `/api/files/**` | `core` | `profile` | Yes | Any | `upload` | `UPLOAD` | `UPLOAD` | ✅ VERIFIED |

---

### 2.3 Company & Workspace Management

| Route ID | Path Pattern | Default Target | Cutover Target | Auth Req. | Roles Allowed | Rate Tier | Timeout | Body Limit | Status |
|---|---|---|---|---|---|---|---|---|---|
| `company` | `/api/company/**` | `core` | `company` | Yes | Any | `api` | `STANDARD_API` | `UPLOAD` | ✅ VERIFIED |
| `company-v1` | `/api/v1/company/**` | `core` | `company` | Yes | Any | `api` | `STANDARD_API` | `UPLOAD` | ✅ VERIFIED |
| `companies` | `/api/companies/**` | `core` | `company` | Yes | Any | `api` | `STANDARD_API` | `UPLOAD` | ✅ VERIFIED |
| `companies-v1` | `/api/v1/companies/**` | `core` | `company` | Yes | Any | `api` | `STANDARD_API` | `UPLOAD` | ✅ VERIFIED |
| `workspaces-v1` | `/api/v1/workspaces/**` | `core` | `company` | Yes | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `company-verification` | `/api/company-verification/**` | `core` | `company` | Yes | Any | `verif_submit` | `UPLOAD` | `UPLOAD` | ✅ VERIFIED |
| `verification-v1` | `/api/v1/verification/**` | `core` | `company` | Yes | Any | `verif_submit` | `UPLOAD` | `UPLOAD` | ✅ VERIFIED |

---

### 2.4 Jobs & Dynamic Application Forms

| Route ID | Path Pattern | Default Target | Cutover Target | Auth Req. | Roles Allowed | Rate Tier | Timeout | Body Limit | Status |
|---|---|---|---|---|---|---|---|---|---|
| `jobs` | `/api/jobs/**` | `core` | `jobs` | Yes | Any | `api` | `STANDARD_API` | `FORM` | ✅ VERIFIED |
| `jobs-v1` | `/api/v1/jobs/**` | `core` | `jobs` | Yes | Any | `api` | `STANDARD_API` | `FORM` | ✅ VERIFIED |
| `jobs-internal` | `/internal/v1/jobs/**` | `jobs` | `jobs` | Yes | `INTERNAL_SERVICE` | `api` | `FAST_API` | `STANDARD` | ✅ VERIFIED |
| `company-forms` | `/api/company/*/forms/**` | `core` | `jobs` | Yes | Any | `api` | `STANDARD_API` | `FORM` | ✅ VERIFIED |
| `company-forms-v1` | `/api/v1/company/*/forms/**` | `core` | `jobs` | Yes | Any | `api` | `STANDARD_API` | `FORM` | ✅ VERIFIED |

---

### 2.5 Job Applications & Lifecycle

| Route ID | Path Pattern | Default Target | Cutover Target | Auth Req. | Roles Allowed | Rate Tier | Timeout | Body Limit | Status |
|---|---|---|---|---|---|---|---|---|---|
| `applications` | `/api/applications/**` | `core` | `application` | Yes | Any | `api` | `STANDARD_API` | `FORM` | ✅ VERIFIED |
| `applications-v1` | `/api/v1/applications/**` | `core` | `application` | Yes | Any | `api` | `STANDARD_API` | `FORM` | ✅ VERIFIED |
| `recruiter-applications` | `/api/recruiter/applications/**` | `core` | `application` | Yes | Any | `api` | `STANDARD_API` | `FORM` | ✅ VERIFIED |
| `recruiter-applications-v1` | `/api/v1/recruiter/applications/**` | `core` | `application` | Yes | Any | `api` | `STANDARD_API` | `FORM` | ✅ VERIFIED |
| `applications-internal` | `/internal/v1/applications/**` | `application` | `application` | Yes | `INTERNAL_SERVICE` | `api` | `FAST_API` | `STANDARD` | ✅ VERIFIED |

---

### 2.6 Interview & Scheduling

| Route ID | Path Pattern | Default Target | Cutover Target | Auth Req. | Roles Allowed | Rate Tier | Timeout | Body Limit | Status |
|---|---|---|---|---|---|---|---|---|---|
| `interviews` | `/api/interviews/**` | `core` | `interview` | Yes | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `interviews-v1` | `/api/v1/interviews/**` | `core` | `interview` | Yes | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `calendar` | `/api/calendar/**` | `core` | `interview` | Yes | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `calendar-v1` | `/api/v1/calendar/**` | `core` | `interview` | Yes | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `calendars-v1` | `/api/v1/calendars/**` | `core` | `interview` | Yes | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `availability-v1` | `/api/v1/availability/**` | `core` | `interview` | Yes | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |

---

### 2.7 Social Network & Professional Connections

| Route ID | Path Pattern | Default Target | Cutover Target | Auth Req. | Roles Allowed | Rate Tier | Timeout | Body Limit | Status |
|---|---|---|---|---|---|---|---|---|---|
| `network-v1` | `/api/v1/network/**` | `core` | `social` | No | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `follows` | `/api/follows/**` | `core` | `social` | No | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `social-internal` | `/internal/v1/social/**` | `social` | `social` | Yes | `INTERNAL_SERVICE` | `api` | `FAST_API` | `STANDARD` | ✅ VERIFIED |

---

### 2.8 Messaging, InMail & Real-Time Chat

| Route ID | Path Pattern | Default Target | Cutover Target | Auth Req. | Roles Allowed | Rate Tier | Timeout | Body Limit | Status |
|---|---|---|---|---|---|---|---|---|---|
| `conversations-v1` | `/api/v1/conversations/**` | `core` | `messaging` | Yes | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `messages-v1` | `/api/v1/messages/**` | `core` | `messaging` | Yes | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `inmail-v1` | `/api/v1/inmail/**` | `core` | `messaging` | Yes | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `messaging-ws` | `/ws/**` | `core` | `messaging` | No | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `messaging-internal` | `/internal/v1/messaging/**` | `messaging` | `messaging` | Yes | `INTERNAL_SERVICE` | `api` | `FAST_API` | `STANDARD` | ✅ VERIFIED |

---

### 2.9 Recommendation & AI Matching

| Route ID | Path Pattern | Default Target | Cutover Target | Auth Req. | Roles Allowed | Rate Tier | Timeout | Body Limit | Status |
|---|---|---|---|---|---|---|---|---|---|
| `recommendations-v1` | `/api/v1/recommendations/**` | `core` | `recommendation`| Yes | Any | `premium_insights`| `COMPLEX_API`| `STANDARD` | ✅ VERIFIED |
| `career-intelligence-v1`| `/api/v1/career-intelligence/**`| `core` | `recommendation`| Yes | Any | `premium_insights`| `COMPLEX_API`| `STANDARD` | ✅ VERIFIED |
| `recommendation-internal`| `/internal/v1/recommendations/**`|`recommendation`|`recommendation`| Yes | `INTERNAL_SERVICE` | `api` | `FAST_API` | `STANDARD` | ✅ VERIFIED |

---

### 2.10 Global Search & Elasticsearch

| Route ID | Path Pattern | Default Target | Cutover Target | Auth Req. | Roles Allowed | Rate Tier | Timeout | Body Limit | Status |
|---|---|---|---|---|---|---|---|---|---|
| `search-v1` | `/api/v1/search/**` | `core` | `search` | No | Any | `search` | `COMPLEX_API` | `STANDARD` | ✅ VERIFIED |
| `search-internal` | `/internal/v1/search/**` | `search` | `search` | Yes | `INTERNAL_SERVICE` | `api` | `FAST_API` | `STANDARD` | ✅ VERIFIED |

---

### 2.11 Billing, Subscriptions & Plans

| Route ID | Path Pattern | Default Target | Cutover Target | Auth Req. | Roles Allowed | Rate Tier | Timeout | Body Limit | Status |
|---|---|---|---|---|---|---|---|---|---|
| `billing` | `/api/billing/**` | `billing` | `billing` | Yes | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `billing-v1` | `/api/v1/billing/**` | `billing` | `billing` | Yes | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `subscription` | `/api/subscription/**` | `billing` | `billing` | Yes | Any | `subscription_lifecycle`| `STANDARD_API`| `STANDARD` | ✅ VERIFIED |
| `subscriptions` | `/api/subscriptions/**` | `billing` | `billing` | Yes | Any | `subscription_lifecycle`| `STANDARD_API`| `STANDARD` | ✅ VERIFIED |
| `subscriptions-v1` | `/api/v1/subscriptions/**` | `billing` | `billing` | Yes | Any | `subscription_lifecycle`| `STANDARD_API`| `STANDARD` | ✅ VERIFIED |

---

### 2.12 Notifications & Delivery

| Route ID | Path Pattern | Default Target | Cutover Target | Auth Req. | Roles Allowed | Rate Tier | Timeout | Body Limit | Status |
|---|---|---|---|---|---|---|---|---|---|
| `notifications` | `/api/notifications/**` | `notification` | `notification` | Yes | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `notifications-v1` | `/api/v1/notifications/**` | `notification` | `notification` | Yes | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `notification-preferences`| `/api/notification-preferences/**`|`notification`|`notification`| Yes | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `notification-preferences-v1`|`/api/v1/notification-preferences/**`|`notification`|`notification`| Yes | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `notification-deliveries` | `/api/admin/notification-deliveries/**`|`notification`|`notification`| Yes | `ADMIN`, `SUPER_ADMIN` | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `notification-deliveries-v1`|`/api/v1/admin/notification-deliveries/**`|`notification`|`notification`| Yes | `ADMIN`, `SUPER_ADMIN` | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `notification-internal` | `/internal/v1/notifications/**` | `notification` | `notification` | Yes | `INTERNAL_SERVICE` | `api` | `FAST_API` | `STANDARD` | ✅ VERIFIED |

---

### 2.13 Governance, Super Admin & Audit

| Route ID | Path Pattern | Default Target | Cutover Target | Auth Req. | Roles Allowed | Rate Tier | Timeout | Body Limit | Status |
|---|---|---|---|---|---|---|---|---|---|
| `audit-v1` | `/api/v1/audit/**` | `core` | `governance` | Yes | `ADMIN`, `SUPER_ADMIN`, `INTERNAL_SERVICE` | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `feature-flags-v1` | `/api/v1/admin/feature-flags/**` | `core` | `governance` | Yes | `ADMIN`, `SUPER_ADMIN` | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `features-evaluate-v1` | `/api/v1/features/evaluate/**` | `core` | `governance` | No | Any | `api` | `FAST_API` | `STANDARD` | ✅ VERIFIED |
| `platform-governance-v1`| `/api/v1/admin/platform/**` | `core` | `governance` | Yes | `ADMIN`, `SUPER_ADMIN` | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `system-health-v1` | `/api/v1/admin/system-health/**` | `core` | `governance` | Yes | `ADMIN`, `SUPER_ADMIN` | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `superadmin-governance` | `/api/super-admin/governance/**` | `core` | `governance` | Yes | `SUPER_ADMIN` | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `governance-internal` | `/internal/v1/governance/**` | `governance` | `governance` | Yes | `INTERNAL_SERVICE` | `api` | `FAST_API` | `STANDARD` | ✅ VERIFIED |
| `superadmin` | `/api/super-admin/**` | `core` | `core` | Yes | `ADMIN`, `SUPER_ADMIN` | `api` | `STANDARD_API` | `UPLOAD` | ✅ VERIFIED |
| `superadmin-v1` | `/api/v1/superadmin/**` | `core` | `core` | Yes | `ADMIN`, `SUPER_ADMIN` | `api` | `STANDARD_API` | `UPLOAD` | ✅ VERIFIED |
| `admin` | `/api/admin/**` | `core` | `core` | Yes | `ADMIN`, `SUPER_ADMIN` | `api` | `STANDARD_API` | `UPLOAD` | ✅ VERIFIED |

---

### 2.14 Webhooks, Integrations & Actuator

| Route ID | Path Pattern | Default Target | Cutover Target | Auth Req. | Roles Allowed | Rate Tier | Timeout | Body Limit | Status |
|---|---|---|---|---|---|---|---|---|---|
| `webhooks` | `/api/webhooks/**` | `core` | `core` | Yes | Any | `api` | `WEBHOOK` | `STANDARD` | ✅ VERIFIED |
| `webhooks-v1` | `/api/v1/webhooks/**` | `core` | `core` | Yes | Any | `api` | `WEBHOOK` | `STANDARD` | ✅ VERIFIED |
| `integrations-v1` | `/api/v1/integrations/**` | `core` | `core` | Yes | Any | `api` | `STANDARD_API` | `STANDARD` | ✅ VERIFIED |
| `analytics` | `/api/analytics/**` | `core` | `core` | Yes | Any | `api` | `COMPLEX_API` | `STANDARD` | ✅ VERIFIED |
| `analytics-v1` | `/api/v1/analytics/**` | `core` | `core` | Yes | Any | `api` | `COMPLEX_API` | `STANDARD` | ✅ VERIFIED |
| `actuator-health` | `/actuator/health/**` | `local` | `local` | No | Any | `api` | `FAST_API` | `AUTH` | ✅ VERIFIED |
| `internal` | `/internal/**` | `local` | `local` | Yes | `INTERNAL_SERVICE` | `api` | `FAST_API` | `STANDARD` | ✅ VERIFIED |

