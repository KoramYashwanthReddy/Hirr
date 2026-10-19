# MODULE 25: API SPECIFICATION
## Customer Credit Ledger & Super Admin Financial Operations Endpoints

---

### 1. Customer Credit Endpoints (`/api/v1/billing/customer/credits`)

All customer endpoints require valid authentication (`@PreAuthorize("isAuthenticated()")`) and enforce tenant-level ownership checks via `BillingOwnershipGuard`.

#### 1.1 Retrieve Customer Credit Balance
- **Method / Path**: `GET /api/v1/billing/customer/credits/balance`
- **Query Parameters**:
  - `billingAccountId` (optional `Long`): Target billing account. If omitted, resolved via authenticated user or company.
  - `companyId` (optional `Long`): Enterprise company ID.
  - `currency` (optional `String`, default `USD`): Balance denomination.
- **Success Response (200 OK)**:
```json
{
  "success": true,
  "message": "Credit balance retrieved successfully",
  "data": {
    "billingAccountId": 1,
    "currency": "USD",
    "availableBalance": 100.00,
    "pendingBalance": 0.00,
    "lifetimeGranted": 150.00,
    "lifetimeConsumed": 50.00,
    "lifetimeRefunded": 0.00,
    "lastEntryReference": "FLE-202610-000042",
    "updatedAt": "2026-10-18T08:15:00"
  }
}
```

#### 1.2 Paginated Ledger History
- **Method / Path**: `GET /api/v1/billing/customer/credits/history`
- **Query Parameters**: `billingAccountId`, `companyId`, `page` (default 0), `size` (default 20).
- **Success Response (200 OK)**: Paginated `PageResponse<FinancialLedgerEntryResponseDto>`.

#### 1.3 Apply Credits to Checkout / Invoice
- **Method / Path**: `POST /api/v1/billing/customer/credits/apply`
- **Request Body**:
```json
{
  "billingAccountId": 1,
  "amount": 25.00,
  "currency": "USD",
  "targetTransactionReference": "INV-202610-0001",
  "idempotencyKey": "IDEMP-APPLY-998811",
  "reason": "Applied during checkout"
}
```
- **Success Response (200 OK)**:
```json
{
  "success": true,
  "message": "Credit applied successfully",
  "data": {
    "billingAccountId": 1,
    "appliedAmount": 25.00,
    "remainingBalance": 75.00,
    "currency": "USD",
    "ledgerEntryReference": "FLE-202610-000043",
    "appliedAt": "2026-10-18T08:16:30"
  }
}
```

---

### 2. Admin Financial Operations Endpoints (`/api/v1/billing/admin/ledger`)

Requires `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN')")`.

#### 2.1 List Ledger Entries
- **Method / Path**: `GET /api/v1/billing/admin/ledger/entries`
- **Query Parameters**: `billingAccountId` (optional), `page` (default 0), `size` (default 20).

#### 2.2 Financial Adjustments Workflow
- **List Adjustments**: `GET /api/v1/billing/admin/ledger/adjustments?status=PENDING_APPROVAL`
- **Get Adjustment**: `GET /api/v1/billing/admin/ledger/adjustments/{id}`
- **Request Adjustment**: `POST /api/v1/billing/admin/ledger/adjustments`
  - Body: `{ "billingAccountId": 1, "adjustmentType": "GOODWILL_CREDIT", "amount": 50.00, "currency": "USD", "reason": "Service disruption" }`
- **Approve Adjustment**: `POST /api/v1/billing/admin/ledger/adjustments/{id}/approve`
  - Body: `{ "approved": true, "approvalNotes": "Approved by senior finance manager" }`
  - *Enforces segregation of duties: Requestor cannot approve their own adjustment.*
- **Reverse Adjustment**: `POST /api/v1/billing/admin/ledger/adjustments/{id}/reverse?reason=Administrative+correction`

#### 2.3 Reconciliation Scan & Remediation
- **Scan Discrepancies**: `POST /api/v1/billing/admin/ledger/reconciliation/scan?billingAccountId=1`
- **Repair Discrepancy**: `POST /api/v1/billing/admin/ledger/reconciliation/repair/{discrepancyId}`
- **Metrics Dashboard**: `GET /api/v1/billing/admin/ledger/metrics`
