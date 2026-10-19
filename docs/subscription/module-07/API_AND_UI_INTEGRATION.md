# Module 07 — REST API & UI Integration

## 1. REST API Specification

### Customer / Tenant Self-Service Endpoints (`SubscriptionScheduleController`)
All customer endpoints require authentication and enforce server-side tenant isolation via `BillingOwnershipGuard`.

#### 1.1 Retrieve Subscription Schedule
- **Route:** `GET /api/v1/billing/subscriptions/{id}/schedule`
- **Security:** Authenticated individual owner or Company Owner / Company Admin.
- **Response:**
```json
{
  "success": true,
  "schedule": {
    "subscriptionId": 400,
    "billingAccountId": 10,
    "companyId": 501,
    "userId": null,
    "intervalUnit": "MONTH",
    "intervalCount": 3,
    "anchorDay": 31,
    "billingInterval": "QUARTERLY",
    "currentPeriodStart": "2025-01-31T10:00:00",
    "currentPeriodEnd": "2025-04-30T10:00:00",
    "nextRenewalDate": "2025-04-30T10:00:00",
    "trialExpirationDate": null,
    "lastSuccessfulRenewalDate": "2025-01-31T10:00:00",
    "autoRenew": true,
    "status": "ACTIVE",
    "timezone": "UTC"
  }
}
```

#### 1.2 Preview Schedule Change
- **Route:** `POST /api/v1/billing/subscriptions/{id}/schedule/preview?unit=MONTH&count=6`
- **Security:** Authenticated authorized subscriber.
- **Behavior:** Non-mutating simulation of future period boundaries.
- **Response:**
```json
{
  "success": true,
  "preview": {
    "subscriptionId": 400,
    "currentIntervalUnit": "MONTH",
    "currentIntervalCount": 3,
    "proposedIntervalUnit": "MONTH",
    "proposedIntervalCount": 6,
    "anchorDay": 31,
    "currentPeriodEnd": "2025-04-30T10:00:00",
    "proposedNextPeriodStart": "2025-04-30T10:00:00",
    "proposedNextPeriodEnd": "2025-10-31T10:00:00",
    "billingAnchorPolicy": "MONTH_END_SNAP_PRESERVE_ANCHOR"
  }
}
```

#### 1.3 Update Schedule Configuration
- **Route:** `PUT /api/v1/billing/subscriptions/{id}/schedule`
- **Security:** Authenticated authorized subscriber.
- **Payload:**
```json
{
  "intervalUnit": "MONTH",
  "intervalCount": 6,
  "anchorDay": 31
}
```

---

### SuperAdmin Management Endpoints (`SuperAdminBillingController`)
- **Route:** `GET /api/super-admin/billing/schedules/due?cutoff=2025-06-01T00:00:00`
  - Paginated retrieval of subscriptions due for renewal.
- **Route:** `GET /api/super-admin/billing/subscriptions/{id}/schedule`
  - Administrative inspection of any tenant's billing schedule.

---

## 2. UI Integration
- SuperAdmin billing console provides visibility into scheduled renewal boundaries and flexible interval configurations.
- Company owner billing portal retrieves `/api/v1/billing/subscriptions/{id}/schedule` to present active service periods and exact upcoming renewal dates without client-side date guessing.
