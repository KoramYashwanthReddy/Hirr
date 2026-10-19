# HirrApp Module 19 — REST API Specification

## 1. Customer Subscription Lifecycle Endpoints

Base Path: `/api/v1/billing/subscriptions/lifecycle`

### 1.1 Get Active Subscription Lifecycle Summary
- **Endpoint**: `GET /api/v1/billing/subscriptions/lifecycle/current`
- **Security**: Authenticated user / company member
- **Response `200 OK`**:
```json
{
  "subscriptionId": 501,
  "status": "CANCEL_SCHEDULED",
  "planName": "Enterprise Growth",
  "currentPeriodStart": "2026-10-01T00:00:00",
  "currentPeriodEnd": "2026-11-01T00:00:00",
  "autoRenew": false,
  "isCancelScheduled": true,
  "scheduledCancellationAt": "2026-10-18T10:30:00",
  "gracePeriodEndDate": null,
  "isInGracePeriod": false,
  "canCancel": false,
  "canReverseCancellation": true,
  "cancellationReason": "COST"
}
```

### 1.2 Request Subscription Cancellation
- **Endpoint**: `POST /api/v1/billing/subscriptions/lifecycle/cancel`
- **Security**: Authenticated customer
- **Request Body**:
```json
{
  "immediate": false,
  "reason": "COST",
  "feedback": "Downsizing team for Q4"
}
```
- **Response `200 OK`**:
```json
{
  "cancellationRef": "CAN-49931846A31",
  "subscriptionId": 501,
  "status": "CANCEL_SCHEDULED",
  "cancellationType": "END_OF_PERIOD",
  "scheduledEffectiveDate": "2026-11-01T00:00:00",
  "immediate": false,
  "accessEntitled": true,
  "message": "Cancellation scheduled for 2026-11-01. You retain access until this date."
}
```

### 1.3 Reverse Scheduled Cancellation
- **Endpoint**: `POST /api/v1/billing/subscriptions/lifecycle/cancel/reverse`
- **Security**: Authenticated customer
- **Response `200 OK`**:
```json
{
  "subscriptionId": 501,
  "status": "ACTIVE",
  "autoRenew": true,
  "message": "Scheduled cancellation reversed successfully. Your subscription remains active and auto-renewal is restored."
}
```

### 1.4 Get Customer Lifecycle History
- **Endpoint**: `GET /api/v1/billing/subscriptions/lifecycle/history`
- **Response `200 OK`**: Array of `SubscriptionLifecycleEventDto`

---

## 2. Super Admin Lifecycle Console Endpoints

Base Path: `/api/super-admin/billing/lifecycle`
Security: `hasRole('SUPER_ADMIN')`

### 2.1 Get Global Lifecycle KPIs
- **Endpoint**: `GET /api/super-admin/billing/lifecycle/metrics`
- **Response `200 OK`**:
```json
{
  "activeSubscriptions": 1420,
  "scheduledCancellations": 18,
  "recentlyCanceled": 34,
  "inGracePeriod": 7,
  "pastDue": 3,
  "expired": 210,
  "reversals": 12,
  "pendingExecution": 2
}
```

### 2.2 Filter Subscriptions by Lifecycle State
- **Endpoint**: `GET /api/super-admin/billing/lifecycle/subscriptions?search=&status=CANCEL_SCHEDULED&page=0&size=20`

### 2.3 Admin Cancel Subscription
- **Endpoint**: `POST /api/super-admin/billing/lifecycle/subscriptions/{id}/cancel`

### 2.4 Admin Reverse Cancellation
- **Endpoint**: `POST /api/super-admin/billing/lifecycle/subscriptions/{id}/reverse-cancellation`

### 2.5 Admin Extend Grace Period
- **Endpoint**: `POST /api/super-admin/billing/lifecycle/subscriptions/{id}/extend-grace-period`
- **Request Body**:
```json
{
  "extendDays": 7,
  "reason": "Customer requested courtesy extension during bank transfer"
}
```

### 2.6 Admin Force Expire
- **Endpoint**: `POST /api/super-admin/billing/lifecycle/subscriptions/{id}/expire`
- **Request Body**:
```json
{
  "reason": "Administrative termination due to breach of terms"
}
```

### 2.7 Trigger On-Demand Lifecycle Sweep
- **Endpoint**: `POST /api/super-admin/billing/lifecycle/trigger-sweep`
- **Response `200 OK`**:
```json
{
  "timestamp": "2026-10-18T03:25:00",
  "cancellationsFinalized": 2,
  "gracePeriodExpirations": 1,
  "nonRenewingExpirations": 0
}
```
