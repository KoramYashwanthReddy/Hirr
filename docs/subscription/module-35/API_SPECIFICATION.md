# Module 35: Subscription Overrides, Exceptions & Approval Workflow Engine — REST API Specification

## 1. Overview & Security Architecture

All Module 35 endpoints are secured using Spring Security with JWT Bearer authentication. Tenant isolation is strictly enforced via `BillingOwnershipGuard` (`assertCompanyAccess` and `assertPlatformAdmin`).

Non-platform admins can never see or modify exceptions belonging to another organization. Privileged Super Admin internal notes are masked (`null`) for all non-platform callers.

---

## 2. Super Admin Exception Management Endpoints

Base path: `/api/v1/admin/subscription-exceptions`

### 2.1 List Exceptions (Paginated & Filtered)
- **Method / URL**: `GET /api/v1/admin/subscription-exceptions`
- **Query Parameters**:
  - `companyId` (Long, optional)
  - `status` (`DRAFT`, `PENDING_REVIEW`, `PENDING_APPROVAL`, `APPROVED`, `SCHEDULED`, `ACTIVE`, `REJECTED`, `EXPIRED`, `REVOKED`, `CANCELLED`, `FAILED`)
  - `category` (`LIFECYCLE`, `ENTITLEMENT`, `CAPACITY`, `BILLING`)
  - `search` (String, optional)
  - `page` (int, default 0), `size` (int, default 50), `sort` (default `id,desc`)
- **Response**: `200 OK` (Spring Page of `SubscriptionExceptionDto`)

### 2.2 Get Exception Detail
- **Method / URL**: `GET /api/v1/admin/subscription-exceptions/{id}`
- **Response**: `200 OK` (`SubscriptionExceptionDto`)

### 2.3 Create Exception Draft
- **Method / URL**: `POST /api/v1/admin/subscription-exceptions`
- **Request Body**: `CreateSubscriptionExceptionRequest`
- **Response**: `201 Created` (`SubscriptionExceptionDto`)

### 2.4 Update Exception Draft
- **Method / URL**: `PUT /api/v1/admin/subscription-exceptions/{id}`
- **Request Body**: `UpdateSubscriptionExceptionRequest`
- **Response**: `200 OK` (`SubscriptionExceptionDto`)

### 2.5 Submit Draft for Approval
- **Method / URL**: `POST /api/v1/admin/subscription-exceptions/{id}/submit`
- **Request Body**: `SubmitSubscriptionExceptionRequest` (optional note)
- **Response**: `200 OK` (`SubscriptionExceptionDto`)

### 2.6 Review Decision
- **Method / URL**: `POST /api/v1/admin/subscription-exceptions/{id}/review`
- **Request Body**: `ReviewSubscriptionExceptionRequest` (`decision`, `comments`)
- **Response**: `200 OK` (`SubscriptionExceptionDto`)

### 2.7 Approve Exception
- **Method / URL**: `POST /api/v1/admin/subscription-exceptions/{id}/approve`
- **Request Body**: `ApproveSubscriptionExceptionRequest` (`comments`)
- **Response**: `200 OK` (`SubscriptionExceptionDto`)
- **Note**: Requesters are blocked from self-approving (`400 Bad Request` / Separation of Duties violation).

### 2.8 Reject Exception
- **Method / URL**: `POST /api/v1/admin/subscription-exceptions/{id}/reject`
- **Request Body**: `RejectSubscriptionExceptionRequest` (`reason`)
- **Response**: `200 OK` (`SubscriptionExceptionDto`)

### 2.9 Revoke Active Exception
- **Method / URL**: `POST /api/v1/admin/subscription-exceptions/{id}/revoke`
- **Request Body**: `RevokeSubscriptionExceptionRequest` (`reason`)
- **Response**: `200 OK` (`SubscriptionExceptionDto`)

### 2.10 Cancel Draft Exception
- **Method / URL**: `POST /api/v1/admin/subscription-exceptions/{id}/cancel`
- **Response**: `200 OK` (`SubscriptionExceptionDto`)

### 2.11 Retry Failed Application
- **Method / URL**: `POST /api/v1/admin/subscription-exceptions/{id}/retry-application`
- **Response**: `200 OK` (`SubscriptionExceptionDto`)

### 2.12 Dashboard Metrics Summary
- **Method / URL**: `GET /api/v1/admin/subscription-exceptions/dashboard-summary`
- **Response**: `200 OK` (`SubscriptionExceptionDashboardSummaryDto` with real counts for total, pending, active, scheduled, expiring soon, failed)

---

## 3. Customer & Company Owner Self-Service Endpoints

Base path: `/api/v1/organizations/{organizationId}/subscription-exceptions`

- `GET /api/v1/organizations/{organizationId}/subscription-exceptions`: List tenant-scoped exceptions
- `GET /api/v1/organizations/{organizationId}/subscription-exceptions/{id}`: View tenant-scoped exception
- `POST /api/v1/organizations/{organizationId}/subscription-exceptions`: Request new exception draft
- `PUT /api/v1/organizations/{organizationId}/subscription-exceptions/{id}`: Edit tenant draft
- `POST /api/v1/organizations/{organizationId}/subscription-exceptions/{id}/submit`: Submit tenant draft for approval review
- `POST /api/v1/organizations/{organizationId}/subscription-exceptions/{id}/cancel`: Cancel pending/draft tenant exception
- `GET /api/v1/organizations/{organizationId}/subscription-exceptions/effective-access`: Real-time inspection of effective status, seat limit, grace period, and active exceptions
