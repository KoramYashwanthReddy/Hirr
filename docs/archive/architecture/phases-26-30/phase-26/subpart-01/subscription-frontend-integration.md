# Module 26 — Subscription Frontend Integration

## 1. Frontend Architectural Alignment
In accordance with HirrApp architecture standards, the frontend uses **Plain HTML, CSS, and Vanilla JavaScript** without external frontend frameworks (React, Angular, or Vue).

The company subscription management UI is housed in:
- `frontend/app/company-owner/business/subscription-billing/subscription-billing.html`
- `frontend/app/company-owner/business/subscription-billing/subscription-billing.css`
- `frontend/app/company-owner/business/subscription-billing/subscription-billing.js`
- `frontend/app/company-owner/business/subscription-billing/subscription-billing.api.js`

And user tier management in:
- `frontend/app/user/subscription/subscription.api.js`
- `frontend/app/user/billing/billing.js`

## 2. API Adapter Methods
The API adapter `subscription-billing.api.js` integrates with the authoritative endpoints:
- `getSubscription(companyId)` -> calls `GET /api/v1/billing/subscriptions/lifecycle/current?companyId=...`
- `cancelSubscription(companyId, reason, immediate)` -> calls `POST /api/v1/billing/subscriptions/lifecycle/cancel`
- `reverseCancellation(companyId)` -> calls `POST /api/v1/billing/subscriptions/lifecycle/cancel/reverse?companyId=...`
- `getSubscriptionHistory(companyId)` -> calls `GET /api/v1/billing/subscriptions/lifecycle/history?companyId=...`

## 3. UI State Representation
The UI renders dynamic status badges and controls based on the subscription state:
- **`ACTIVE`:** Green "Active Subscription" badge; displays renewal date and "Manage Tier" / "Cancel Subscription" options.
- **`CANCEL_SCHEDULED`:** Amber "Cancellation Scheduled" badge; informs the user that features remain available until the period end date, and provides a prominent **"Keep Plan / Reverse Cancellation"** button.
- **`EXPIRED` / `CANCELLED`:** Red status badge; offers plan tier selection and upgrade options.

