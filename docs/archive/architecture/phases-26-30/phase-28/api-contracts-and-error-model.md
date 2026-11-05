# Module 28 — API Contracts and Error Model

## 1. Overview

Module 28 exposes unified RESTful endpoints for recruitment entitlement pre-flight validation, reservation lifecycle management, usage telemetry, and cross-service fast-path evaluations.

---

## 2. API Endpoint Catalog

### 1. Pre-flight Entitlement Check
- **Endpoint:** `POST /api/v1/entitlements/enforce/check`
- **Request Body:**
  ```json
  {
    "companyId": 1001,
    "featureKey": "INTERVIEW_SCHEDULING",
    "requestedUnits": 1,
    "correlationId": "corr-8f192b"
  }
  ```
- **Response (`200 OK`):**
  ```json
  {
    "success": true,
    "message": "Entitlement check evaluated",
    "data": {
      "allowed": true,
      "tenantId": 1001,
      "featureKey": "INTERVIEW_SCHEDULING",
      "reasonCode": "PERMITTED",
      "reasonMessage": "Access permitted with metered quota",
      "unitsRequested": 1,
      "unitsRemaining": 35,
      "resetAt": "2026-11-25T00:00:00Z",
      "correlationId": "corr-8f192b"
    }
  }
  ```

---

### 2. Quota Reservation
- **Endpoint:** `POST /api/v1/entitlements/enforce/reserve`
- **Request Body:**
  ```json
  {
    "companyId": 1001,
    "featureKey": "INTERVIEW_SCHEDULING",
    "quantity": 2,
    "idempotencyKey": "res-idem-491a",
    "ttlSeconds": 900
  }
  ```
- **Response (`201 Created`):**
  ```json
  {
    "success": true,
    "message": "Quota reserved successfully",
    "data": {
      "reservationId": "f7d3a8e1-5b2c-49a7-96a1-0a811c759021",
      "companyId": 1001,
      "featureKey": "INTERVIEW_SCHEDULING",
      "status": "RESERVED",
      "quantity": 2,
      "expiresAt": "2026-10-31T16:19:00Z",
      "remainingUnits": 33,
      "effectiveUsage": 17,
      "quotaLimit": 50,
      "idempotencyKey": "res-idem-491a",
      "message": "Quota reserved successfully"
    }
  }
  ```

---

### 3. Commit Reservation
- **Endpoint:** `POST /api/v1/entitlements/enforce/commit`
- **Request Body:**
  ```json
  {
    "reservationId": "f7d3a8e1-5b2c-49a7-96a1-0a811c759021",
    "companyId": 1001,
    "idempotencyKey": "commit-idem-912b",
    "reason": "Technical Round 1 scheduled with Candidate 452"
  }
  ```
- **Response (`200 OK`):**
  ```json
  {
    "success": true,
    "message": "Quota reservation committed",
    "data": {
      "reservationId": "f7d3a8e1-5b2c-49a7-96a1-0a811c759021",
      "companyId": 1001,
      "featureKey": "INTERVIEW_SCHEDULING",
      "status": "COMMITTED",
      "quantity": 2,
      "remainingUnits": 33,
      "effectiveUsage": 17,
      "quotaLimit": 50,
      "message": "Reservation successfully committed to usage ledger"
    }
  }
  ```

---

### 4. Release Reservation
- **Endpoint:** `POST /api/v1/entitlements/enforce/release`
- **Request Body:**
  ```json
  {
    "reservationId": "f7d3a8e1-5b2c-49a7-96a1-0a811c759021",
    "companyId": 1001,
    "reason": "Candidate declined interview slot"
  }
  ```
- **Response (`200 OK`):**
  ```json
  {
    "success": true,
    "message": "Quota reservation released",
    "data": {
      "reservationId": "f7d3a8e1-5b2c-49a7-96a1-0a811c759021",
      "companyId": 1001,
      "featureKey": "INTERVIEW_SCHEDULING",
      "status": "RELEASED",
      "quantity": 2,
      "remainingUnits": 35,
      "message": "Reservation released successfully"
    }
  }
  ```

---

### 5. Company Usage Summary
- **Endpoint:** `GET /api/v1/entitlements/enforce/usage?companyId=1001`
- **Response (`200 OK`):**
  ```json
  {
    "success": true,
    "message": "Usage summary retrieved",
    "data": {
      "companyId": 1001,
      "planId": "COMPANY_PRO",
      "planVersion": 1,
      "subscriptionStatus": "ACTIVE",
      "isEntitled": true,
      "features": {
        "APPLICATION_PIPELINE": {
          "featureKey": "APPLICATION_PIPELINE",
          "entitled": true,
          "type": "BOOLEAN"
        },
        "INTERVIEW_SCHEDULING": {
          "featureKey": "INTERVIEW_SCHEDULING",
          "entitled": true,
          "type": "METERED",
          "isUnlimited": false,
          "quotaLimit": 50,
          "committedUsage": 15,
          "activeReservedUsage": 2,
          "effectiveUsage": 17,
          "remainingUnits": 33,
          "resetCountdownSeconds": 2160000
        }
      }
    }
  }
  ```

---

## 3. Standardized HTTP Error Model

| HTTP Status | Exception Class | Reason Code | Trigger Scenario |
| :--- | :--- | :--- | :--- |
| **401 Unauthorized** | `UnauthorizedException` | `UNAUTHENTICATED` | Request missing valid JWT or SecurityContext credentials. |
| **403 Forbidden** | `AccessDeniedException` | `UNAUTHORIZED_TENANT` | Authenticated user is not an active member of `companyId`. |
| **403 Forbidden** | `AccessDeniedException` | `INSUFFICIENT_ROLE` | User does not have `RECRUITER` or `COMPANY_ADMIN` role. |
| **403 Forbidden** | `RecruitmentEntitlementDeniedException` | `FEATURE_NOT_ENTITLED` | Requested feature is disabled in company subscription plan. |
| **403 Forbidden** | `RecruitmentEntitlementDeniedException` | `SUBSCRIPTION_INACTIVE` | Subscription is expired, canceled, or past due. |
| **409 Conflict** | `IdempotencyConflictException` | `IDEMPOTENCY_CONFLICT` | Idempotency key reused with different payload parameters. |
| **429 Too Many Requests** | `RecruitmentQuotaExceededException` | `QUOTA_EXCEEDED` | Metered quota exhausted for current billing cycle. |
| **503 Service Unavailable**| `IllegalStateException` | `SYSTEM_UNAVAILABLE` | External dependency unavailable during fail-closed check. |

