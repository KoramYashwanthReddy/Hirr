# SHARED API CONTRACT CATALOG

## HirrApp Microservices Migration — Module 06

**Scope:** Canonical Synchronous REST Contracts across Microservices  
**Specification:** OpenAPI 3.1 (`contracts/schemas/openapi/internal-api-v1.yaml`)  
**Status:** ACTIVE  

---

## 1. Catalog Overview

The Shared API Contract Catalog registers all synchronous internal REST communication contracts between HirrApp microservices. Calls across internal boundaries are mediated by the Edge API Gateway (`hyrrapp-gateway`) or executed over private VPC networks using OpenFeign signed with HMAC credentials (`InternalHmacSigner`).

---

## 2. API Contract Inventory

| Contract Code | Endpoint URI | HTTP Method | Owning Service | Consuming Services | Request Contract DTO | Response Contract DTO | Error Contract | Version |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **API-FORM-001** | `/internal/v1/jobs/{jobId}/form-schema` | `GET` | `hyrrapp-job-service` | `hyrrapp-application-service`, Gateway | Path param: `jobId` | `JobFormVersionDto` | `ErrorResponse` | `v1` |
| **API-FORM-002** | `/internal/v1/jobs/{jobId}/form-schema/validate` | `POST` | `hyrrapp-job-service` | `hyrrapp-application-service` | `JobFormSubmissionValidationRequest` | `JobFormValidationResultDto` | `ErrorResponse` | `v1` |
| **API-COMP-001** | `/internal/v1/companies/{companyId}/status` | `GET` | `hyrrapp-company-service` | `hyrrapp-job-service`, Gateway | Path param: `companyId` | `ApiResponse<CompanyStatusDto>` | `ErrorResponse` | `v1` |
| **API-BILL-001** | `/internal/v1/billing/quotas/jobs/check-and-reserve` | `POST` | `hyrrapp-billing-service` | `hyrrapp-job-service` | `QuotaReservationRequest` | `QuotaReservationResultDto` | `ErrorResponse` | `v1` |
| **API-BILL-002** | `/internal/v1/billing/plans` | `GET` | `hyrrapp-billing-service` | Gateway, Monolith | None | `ApiResponse<List<SubscriptionPlanDto>>` | `ErrorResponse` | `v1` |
| **API-BILL-003** | `/internal/v1/billing/entitlements/{companyId}` | `GET` | `hyrrapp-billing-service` | `hyrrapp-job-service`, Gateway | Path param: `companyId` | `ApiResponse<CompanySubscriptionDto>` | `ErrorResponse` | `v1` |
| **API-NOTIF-001**| `/internal/v1/notifications/dispatch` | `POST` | `hyrrapp-notification-service` | All Services | `DispatchNotificationRequest` | `ApiResponse<NotificationRecordDto>` | `ErrorResponse` | `v1` |
| **API-APP-001**  | `/internal/v1/applications/{id}/summary` | `GET` | `hyrrapp-application-service` | `hyrrapp-interview-service` | Path param: `id` | `ApplicationSummaryDto` | `ErrorResponse` | `v1` |
| **API-USER-001** | `/internal/v1/users/{userId}/status` | `GET` | `hyrrapp-identity-service` | `hyrrapp-company-service` | Path param: `userId` | `UserAccountStatusDto` | `ErrorResponse` | `v1` |

---

## 3. Standard Envelope & Error Response Structure

Every REST API response returned across internal service boundaries complies with either `ApiResponse<T>` or `ErrorResponse`:

### 3.1 Success Envelope (`ApiResponse<T>`)
```json
{
  "success": true,
  "code": "SUCCESS",
  "message": "Form schema retrieved successfully",
  "data": { ... },
  "timestamp": "2026-10-24T12:00:00"
}
```

### 3.2 Error Structure (`ErrorResponse`)
```json
{
  "success": false,
  "status": 400,
  "error": "Bad Request",
  "code": "VALIDATION_ERROR",
  "message": "One or more fields failed validation",
  "path": "/internal/v1/jobs/102/form-schema/validate",
  "fieldErrors": {
    "years_experience": "Years of experience must be between 0 and 50"
  },
  "correlationId": "corr-9988-7766",
  "requestId": "req-12345",
  "timestamp": "2026-10-24T12:00:00"
}
```
* **Security Redaction Guarantee:** Error responses never serialize stack traces, database table names, SQL queries, or environment variables to callers.
