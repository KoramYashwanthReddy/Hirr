# Module 53: Super Admin Revenue Analytics API Specification

All endpoints are hosted under `/api/super-admin/billing/analytics/**` and require `ROLE_ADMIN` or `ROLE_SUPER_ADMIN` privileges.

---

## 1. Endpoints Summary

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/summary` | Executive revenue summary (MRR, ARR, Net New, Movements, Counts, ARPA). |
| `GET` | `/trends` | Multi-month MRR and ARR run-rate trend points. |
| `GET` | `/by-plan` | Recurring revenue breakdown by subscription plan. |
| `GET` | `/by-interval` | Recurring revenue breakdown by billing interval. |
| `GET` | `/by-segment` | Recurring revenue breakdown by customer audience segment. |
| `GET` | `/drilldown` | Paginated contributing subscriptions drill-down with status filtering. |
| `GET` | `/snapshots` | Retrieve historical metric snapshots. |
| `POST` | `/snapshots/generate` | Idempotently calculate and persist a revenue metric snapshot. |
| `GET` | `/export` | Download audit-logged CSV revenue report. |

---

## 2. Request & Response Samples

### 2.1 Get Summary
`GET /api/super-admin/billing/analytics/summary?period=current_month&currency=INR`

**Response (`200 OK`)**:
```json
{
  "status": "SUCCESS",
  "message": "Revenue analytics summary retrieved",
  "data": {
    "currency": "INR",
    "currentMrr": 2498.00,
    "currentArr": 29976.00,
    "newMrr": 1000.00,
    "expansionMrr": 0.00,
    "contractionMrr": 0.00,
    "churnedMrr": 500.00,
    "netNewMrr": 500.00,
    "activePayingSubscriptions": 2,
    "activeBillingAccounts": 2,
    "arpa": 1249.00,
    "arps": 1249.00,
    "mrrGrowthPercent": 4.2,
    "subscriptionGrowthPercent": 5.0,
    "currencyBreakdown": {
      "INR": 2498.00,
      "USD": 49.00
    },
    "reportingPeriod": "Current Month",
    "reportingCutoff": "2026-10-18T19:30:00",
    "dataCompleteness": "COMPLETE"
  }
}
```

### 2.2 Contributing Subscriptions Drill-Down
`GET /api/super-admin/billing/analytics/drilldown?currency=INR&status=ACTIVE&page=0&size=10`

**Response (`200 OK`)**:
```json
{
  "status": "SUCCESS",
  "message": "Contributing subscriptions retrieved",
  "data": {
    "content": [
      {
        "subscriptionId": 101,
        "billingAccountId": 201,
        "companyId": null,
        "userId": 501,
        "planCode": "PRO_MONTHLY",
        "planName": "Pro Monthly",
        "subscriberType": "INDIVIDUAL_USER",
        "currency": "INR",
        "contractualPrice": 999.00,
        "billingInterval": "MONTHLY",
        "normalizedMrr": 999.00,
        "status": "ACTIVE",
        "currentPeriodStart": "2026-10-01T00:00:00",
        "currentPeriodEnd": "2026-11-01T00:00:00",
        "createdAt": "2026-10-01T12:00:00"
      }
    ],
    "totalElements": 1,
    "totalPages": 1,
    "number": 0,
    "size": 10
  }
}
```
