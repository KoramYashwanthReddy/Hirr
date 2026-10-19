# API SPECIFICATION

## Module 16 — HirrApp Subscription Platform

---

## 1. Customer Entitlements API (`EntitlementCustomerController`)

Base Path: `/api/v1/billing/entitlements`

### 1.1 Get My Active Entitlements
- **Method**: `GET /me`
- **Security**: Authenticated User
- **Response**: `200 OK`
```json
{
  "billingAccountId": 101,
  "subscriptionId": 801,
  "planId": 1,
  "planCode": "pro",
  "planName": "Career Pro",
  "subscriptionStatus": "ACTIVE",
  "effectiveFrom": "2026-10-18T00:00:00",
  "effectiveTo": "2026-11-18T00:00:00",
  "activeEntitlements": [
    {
      "id": 1001,
      "featureCode": "JOB_POSTINGS",
      "featureName": "Active Job Postings",
      "valueType": "NUMERIC",
      "numericValue": 75,
      "source": "PLAN",
      "status": "ACTIVE"
    },
    {
      "id": 1002,
      "featureCode": "AI_MATCHING",
      "featureName": "AI-Powered Candidate Match Scoring",
      "valueType": "BOOLEAN",
      "booleanValue": true,
      "source": "PLAN",
      "status": "ACTIVE"
    }
  ],
  "activeOverrides": []
}
```

### 1.2 Check Feature Capability
- **Method**: `GET /check?featureCode=AI_MATCHING`
- **Security**: Authenticated User
- **Response**: `200 OK`
```json
{
  "featureCode": "AI_MATCHING",
  "hasAccess": true
}
```

### 1.3 Get Numeric Limit
- **Method**: `GET /limits/{featureCode}`
- **Security**: Authenticated User
- **Response**: `200 OK`
```json
{
  "featureCode": "JOB_POSTINGS",
  "limit": 75,
  "isUnlimited": false
}
```

---

## 2. Super Admin Entitlements API (`EntitlementAdminController`)

Base Path: `/api/super-admin/billing/entitlements`
Security: `ROLE_SUPER_ADMIN`

### 2.1 Get Subscription Entitlements
- **Method**: `GET /subscriptions/{subscriptionId}`
- **Response**: `200 OK` — List of `SubscriptionEntitlementDto`

### 2.2 Re-provision Subscription Entitlements
- **Method**: `POST /subscriptions/{subscriptionId}/reprovision`
- **Response**: `200 OK` — List of updated `SubscriptionEntitlementDto`

### 2.3 Get Account Entitlement Summary
- **Method**: `GET /accounts/{billingAccountId}`
- **Response**: `200 OK` — `AccountEntitlementsSummaryDto`

### 2.4 Create Administrative Override
- **Method**: `POST /overrides`
- **Body**: `CreateEntitlementOverrideRequest`
```json
{
  "billingAccountId": 101,
  "featureCode": "JOB_POSTINGS",
  "featureName": "Emergency Job Postings Override",
  "valueType": "NUMERIC",
  "numericValue": 150,
  "reason": "Enterprise customer contract extension exception",
  "effectiveDays": 30
}
```
- **Response**: `200 OK` — `EntitlementOverrideDto`

### 2.5 Revoke Administrative Override
- **Method**: `DELETE /overrides/{overrideId}`
- **Response**: `204 No Content`

### 2.6 Run Reconciliation Sweep
- **Method**: `POST /reconciliation/execute`
- **Response**: `200 OK` — `EntitlementReconciliationReportDto`
