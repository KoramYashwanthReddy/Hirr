# Module 41: Authorization Matrix & Ownership Rules

## 1. Authoritative Ownership Model

In HirrApp, ownership follows an authoritative hierarchy grounded in PostgreSQL relations:

```
┌────────────────────────────────────────────────────────┐
│                   Authenticated User                   │
└───────────────┬────────────────────────┬───────────────┘
                │                        │
       (Individual User)          (Company Member)
                │                        │
                ▼                        ▼
┌────────────────────────┐      ┌────────────────────────┐
│   Individual Billing   │      │    Company Billing     │
│        Account         │      │        Account         │
│  (account_type = IND)  │      │  (account_type = COMP) │
└───────────────┬────────┘      └────────┬───────────────┘
                │                        │
                ▼                        ▼
┌────────────────────────────────────────────────────────┐
│                      Subscription                      │
│     (userId = ? OR companyId = ? AND member ACTIVE)    │
└────────────────────────┬───────────────────────────────┘
                         │
        ┌────────────────┼────────────────┬────────────────┐
        ▼                ▼                ▼                ▼
┌──────────────┐ ┌──────────────┐ ┌──────────────┐ ┌──────────────┐
│  Invoices &  │ │ Payments &   │ │ Quotas &     │ │ Company Seat │
│  PDFs        │ │ Refunds      │ │ Metred Usage │ │ Allocations  │
└──────────────┘ └──────────────┘ └──────────────┘ └──────────────┘
```

---

## 2. API Authorization Matrix

| Resource Category | Endpoint / Action | Minimum Required Authority / Role | Authoritative Ownership Scope |
| :--- | :--- | :--- | :--- |
| **Subscription Lifecycle** | `GET /api/v1/billing/subscriptions/lifecycle/current` | `isAuthenticated()` | Authenticated user or company owner/admin |
| **Subscription Lifecycle** | `POST /api/v1/billing/subscriptions/lifecycle/cancel` | `isAuthenticated()` | Active subscription owner or company owner |
| **Subscription Plan Change** | `POST /api/v1/billing/subscriptions/{id}/plan-change/preview` | `isAuthenticated()` | Verified subscription owner or company admin |
| **Subscription Plan Change** | `POST /api/v1/billing/subscriptions/{id}/plan-change/confirm` | `isAuthenticated()` | Subscription owner or delegated `BILLING_PLAN_UPGRADE` |
| **Billing Accounts** | `GET /api/v1/billing/accounts/{id}` | `isAuthenticated()` | Individual account owner or active company admin |
| **Billing Accounts** | `PUT /api/v1/billing/accounts/{id}` | `isAuthenticated()` | Individual owner or company owner |
| **Invoices** | `GET /api/v1/billing/customer/invoices` | `isAuthenticated()` | Authenticated user or active company admin |
| **Invoices** | `GET /api/v1/billing/customer/invoices/{id}` | `isAuthenticated()` | Verified invoice owner (`userId` or `companyId`) |
| **Invoice Documents** | `GET /api/v1/billing/customer/invoices/{id}/download` | `isAuthenticated()` | Verified invoice owner (`userId` or `companyId`) |
| **Payments** | `GET /api/v1/billing/checkout/payments/{id}` | `isAuthenticated()` | Transaction customer (`userId` or `companyId`) |
| **Refunds** | `POST /api/v1/billing/refunds/request` | `isAuthenticated()` | Transaction customer and account manager |
| **Credit Balances** | `GET /api/v1/billing/customer/credits/balance` | `isAuthenticated()` | Verified billing account owner or company admin |
| **Credit Ledger** | `GET /api/v1/billing/customer/credits/history` | `isAuthenticated()` | Verified billing account owner or company admin |
| **Credit Application** | `POST /api/v1/billing/customer/credits/apply` | `isAuthenticated()` | Account owner or delegated `BILLING_CREDIT_ADJUST` |
| **Quota Summary** | `GET /api/v1/billing/quotas` | `isAuthenticated()` | Authenticated user or active company member |
| **Quota Reservation** | `POST /api/v1/billing/quotas/reserve` | `isAuthenticated()` | Authenticated tenant owner or company member |
| **Quota Release** | `POST /api/v1/billing/quotas/release` | `isAuthenticated()` | **Verified billing account owner or company admin** |
| **Usage Metering** | `GET /api/v1/billing/usage` | `isAuthenticated()` | **Verified billing account owner or company admin** |
| **Usage History** | `GET /api/v1/billing/usage/history` | `isAuthenticated()` | **Verified billing account owner or company admin** |
| **Company Seats** | `GET /api/v1/billing/company/{id}/seats/inventory`| `isAuthenticated()` | Active company owner, admin, or delegated viewer |
| **Company Seats** | `POST /api/v1/billing/company/{id}/seats/allocate`| `isAuthenticated()` | Company owner or company admin |
| **Super Admin Diagnostics** | `GET /api/v1/billing/admin/security/authorization/*`| `ROLE_ADMIN` / `SUPER_ADMIN` | Platform administrator (audited) |

---

## 3. Delegated Billing Permission Catalog (Module 33 Alignment)

When a company user is not a `COMPANY_OWNER` or `COMPANY_ADMIN`, access is granted **only** if the user possesses an active delegated assignment in `BillingPermissionAssignmentEntity`:

- `BILLING_INVOICE_VIEW`: Permits reading company invoices.
- `BILLING_INVOICE_DOWNLOAD`: Permits downloading PDF invoices.
- `BILLING_SUBSCRIPTION_CHANGE`: Permits plan upgrades and downgrades.
- `BILLING_REFUND_REQUEST`: Permits submitting customer refund requests.
- `BILLING_CREDIT_ADJUST`: Permits applying wallet credits.
- `BILLING_MEMBERS_VIEW`: Permits inspecting seat assignments.

High-risk actions (e.g. ownership transfer, cancellation, tax configuration) require explicit `COMPANY_OWNER` authority and cannot be delegated to standard members.
