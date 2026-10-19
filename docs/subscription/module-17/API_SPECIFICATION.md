# API SPECIFICATION

## Module 17 — HirrApp Subscription Platform

---

## 1. Customer Endpoints (`RenewalCustomerController`)

Base Path: `/api/v1/billing/renewals`

### 1.1 Get Customer Renewal Summary
- **Method**: `GET /summary`
- **Security**: Authenticated User
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "Renewal summary retrieved successfully",
  "data": {
    "subscriptionId": 801,
    "billingAccountId": 101,
    "status": "ACTIVE",
    "planName": "Career Pro",
    "planCode": "pro",
    "renewalAmount": 4999.00,
    "currency": "INR",
    "currentPeriodStart": "2026-09-15T00:00:00",
    "currentPeriodEnd": "2026-10-15T00:00:00",
    "nextBillingDate": "2026-10-15T00:00:00",
    "autoRenew": true,
    "paymentRequired": false,
    "inGracePeriod": false,
    "gracePeriodEndDate": null,
    "recurringConsentStatus": "AUTHORIZED"
  }
}
```

### 1.2 Toggle Auto-Renewal Preference
- **Method**: `POST /auto-renew/toggle?enabled={true|false}`
- **Security**: Authenticated User
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "Auto-renewal setting updated",
  "data": {
    "subscriptionId": 801,
    "autoRenew": false
  }
}
```

---

## 2. Super Admin Operations Endpoints (`RenewalAdminController`)

Base Path: `/api/super-admin/billing/renewals`
Security: `ROLE_SUPER_ADMIN`

### 2.1 Get Renewal Queue
- **Method**: `GET /queue?status={status}&subscriptionId={id}&page=0&size=20`
- **Response**: `200 OK` — Page of `SubscriptionRenewalDto`

### 2.2 Get Specific Renewal Record
- **Method**: `GET /{renewalId}`
- **Response**: `200 OK` — `SubscriptionRenewalDto`

### 2.3 Trigger Automated Renewal Job
- **Method**: `POST /trigger-job`
- **Response**: `200 OK` — `RenewalExecutionSummaryDto`
```json
{
  "success": true,
  "message": "Automated renewal job executed successfully",
  "data": {
    "totalScanned": 15,
    "renewedCount": 12,
    "failedCount": 1,
    "paymentRequiredCount": 1,
    "expiredOrCancelledCount": 1,
    "reclaimedLeasesCount": 0,
    "executedAt": "2026-10-18T01:00:00"
  }
}
```

### 2.4 Retry Failed Renewal
- **Method**: `POST /{renewalId}/retry`
- **Response**: `200 OK` — `SubscriptionRenewalDto`

### 2.5 Reconcile Ambiguous Renewal
- **Method**: `POST /{renewalId}/reconcile`
- **Body**:
```json
{
  "action": "ALLOW_RETRY",
  "providerPaymentId": "pay_rzp_manual_123",
  "notes": "Verified manual bank transfer settlement."
}
```
- **Response**: `200 OK` — `SubscriptionRenewalDto`

### 2.6 Reclaim Abandoned Worker Leases
- **Method**: `POST /reclaim-leases`
- **Response**: `200 OK` — `{ "reclaimedCount": 2 }`
