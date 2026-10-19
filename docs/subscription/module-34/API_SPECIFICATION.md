# Module 34: Enterprise Contracts & Custom Pricing Engine — API Specification

## 1. Customer Portal Endpoints (`/api/v1/organizations/{organizationId}/**`)
Protected by `BillingOwnershipGuard` and Module 33 RBAC (`CONTRACT_VIEW`).

### A. Resolve Authoritative Subscription Pricing
`GET /api/v1/organizations/{organizationId}/subscription-pricing`
- **Query Parameters:**
  - `planId` (Long, optional)
  - `seats` (Integer, default: 1)
  - `currency` (String, default: "INR")
  - `interval` (BillingInterval, default: "ANNUAL")
- **Response `200 OK`:**
```json
{
  "contractPriceApplied": true,
  "contractId": 1,
  "contractNumber": "CTR-2026-001",
  "planId": 5,
  "planName": "Acme Platinum Tier",
  "planCode": "ENTERPRISE",
  "billingInterval": "ANNUAL",
  "currency": "INR",
  "standardPlanPrice": 200000.00,
  "negotiatedBasePrice": 150000.00,
  "committedSeats": 10,
  "requestedSeats": 12,
  "additionalSeats": 2,
  "additionalSeatPrice": 5000.00,
  "additionalSeatsTotal": 10000.00,
  "subtotalBeforeDiscount": 160000.00,
  "discountType": "NONE",
  "discountValue": 0.00,
  "discountAmount": 0.00,
  "preTaxTotal": 160000.00,
  "taxRate": 0.18,
  "taxAmount": 28800.00,
  "finalPayableAmount": 188800.00,
  "pricingExplanation": "Enterprise Contract CTR-2026-001: Negotiated base INR 150000.00 covers 10 seats. 2 additional seats @ 5000.00 = 10000.00. Tax (18%): 28800.00. Total: INR 188800.00."
}
```

### B. View Organization Contracts
`GET /api/v1/organizations/{organizationId}/enterprise-contract`
- Returns active and eligible contracts for the organization with internal notes masked.

---

## 2. Platform Operations & Super Admin Endpoints (`/api/v1/admin/enterprise-contracts/**`)
Protected by `Role.SUPER_ADMIN` or delegated `CONTRACT_MANAGE` / `CONTRACT_APPROVE`.

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/summary` | Operational KPIs (Total, Draft, Pending, Active, Expiring, Suspended). |
| `GET` | `?companyId=&status=&search=&page=&size=` | Paginated search of enterprise contracts. |
| `POST` | `/` | Create new enterprise contract draft. |
| `GET` | `/{contractId}` | Retrieve detailed contract record (includes confidential internal notes). |
| `PUT` | `/{contractId}` | Update draft contract commercial terms before approval. |
| `POST` | `/{contractId}/submit` | Submit draft for formal approval review. |
| `POST` | `/{contractId}/review` | Record reviewer notes and change requests. |
| `POST` | `/{contractId}/approve` | Approve commercial terms and publish version (creator prohibited). |
| `POST` | `/{contractId}/reject` | Reject contract with documented reason. |
| `POST` | `/{contractId}/suspend` | Put contract on administrative hold. |
| `POST` | `/{contractId}/resume` | Release hold and reactivate contract. |
| `POST` | `/{contractId}/terminate` | Terminate contract irreversibly. |
| `GET` | `/{contractId}/versions` | List historical immutable version snapshots. |
| `POST` | `/{contractId}/versions` | Create new version amendment ($v1 \rightarrow v2$). |
| `GET` | `/{contractId}/history` | Retrieve complete chronological audit trail. |
| `GET` | `/{contractId}/documents` | Retrieve uploaded legal agreements and amendments. |
| `POST` | `/{contractId}/pricing-preview` | Test commercial pricing calculations prior to execution. |
