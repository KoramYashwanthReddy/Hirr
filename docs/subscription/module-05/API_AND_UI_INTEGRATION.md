# HirrApp Subscription Platform — Module 05: API and UI Integration

## 1. Overview

Module 05 integrates the Pricing Engine into existing administrative and public API surfaces, providing secure price resolution, price history audit inspection, controlled price updates, and scheduled price cancellations without breaking existing consumers.

---

## 2. API Endpoints Specification

### 2.1 Public / Customer-Facing Endpoints
Accessible to anonymous or authenticated customers during plan discovery and checkout:

#### `GET /api/v1/plans/{code}/price`
- **Description**: Resolves the authoritative current or point-in-time price for a plan code.
- **Query Parameters**:
  - `effectiveAt` *(optional)*: ISO-8601 evaluation timestamp (e.g., `2026-10-17T20:00:00`). Defaults to server time `now()`.
  - `currency` *(optional)*: Target ISO currency (e.g. `USD`, `INR`). Defaults to plan default currency.
  - `interval` *(optional)*: Target billing interval (`MONTHLY`, `YEARLY`, `QUARTERLY`). Defaults to plan default interval.
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "Plan price resolved successfully",
  "data": {
    "planId": 100,
    "planCode": "PRO-TIER",
    "planVersionId": 1,
    "amount": 49.99,
    "currency": "USD",
    "billingInterval": "MONTHLY",
    "pricingType": "STANDARD",
    "effectiveStartDate": "2026-09-15T00:00:00",
    "evaluationTimestamp": "2026-10-17T20:00:00",
    "priceHistoryId": 201
  }
}
```

---

### 2.2 Super Admin / Plan Management Endpoints
Protected by `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")`:

#### 1. `GET /api/super-admin/billing/plans/{id}/prices/history`
- **Description**: Returns all historical, current, and scheduled price records for a plan, sorted newest first.
- **Response**: `200 OK` with `List<PriceHistoryDto>`.

#### 2. `GET /api/super-admin/billing/plans/{id}/prices/resolve`
- **Description**: Authoritatively evaluates and returns the price snapshot for administrative verification.
- **Query Parameters**: `effectiveAt`, `currency`, `interval`.

#### 3. `POST /api/super-admin/billing/plans/{id}/prices/change`
- **Description**: Submits an immediate or future-dated price change.
- **Request Body**:
```json
{
  "amount": 59.99,
  "currency": "USD",
  "billingInterval": "MONTHLY",
  "pricingType": "STANDARD",
  "effectiveStartDate": "2026-11-01T00:00:00",
  "changeReason": "Annual inflation and infrastructure cost adjustment"
}
```
- **Response**: `200 OK` with created `PriceHistoryDto` (status `SCHEDULED` if future-dated, `ACTIVE` if immediate).

#### 4. `POST /api/super-admin/billing/plans/prices/{priceId}/cancel`
- **Description**: Revokes a previously scheduled price change before it activates.
- **Request Body**:
```json
{
  "reason": "Cancelled per executive decision"
}
```
- **Response**: `200 OK` with updated `PriceHistoryDto` (status `CANCELLED`).

---

## 3. Frontend & Admin UI Integration

1. **Super Admin Billing Console** (`/app/superadmin/billing/index.html`):
   - Price Management modal displays the active price alongside an audit history table with columns: `Amount`, `Currency`, `Interval`, `Status`, `Effective Dates`, `Supersedes #`, `Created By`, and `Reason`.
   - Admin action allows scheduling upcoming price changes with calendar date-pickers.
2. **Customer Plan Selection**:
   - Customer checkout calls `GET /api/v1/plans/{code}/price` to fetch authoritative figures.
   - Any client-side price tampering is eliminated because Checkout Orchestration independently verifies the figure via `PricingEngineService.resolvePrice()`.
