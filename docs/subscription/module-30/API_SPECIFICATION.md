# Module 30: API Specification

## 1. Customer Endpoints (`/api/v1/billing/usage`)
All customer endpoints require authentication and enforce tenant isolation via `BillingOwnershipGuard`.

### `GET /api/v1/billing/usage/summary`
Returns comprehensive usage history including current period consumption, past closed periods, active rollover balances, and pending overages.

### `GET /api/v1/billing/usage/periods`
Paginated query of period summaries for the authenticated customer account.

### `GET /api/v1/billing/usage/periods/{periodId}`
Fetches granular period summary. Guaranteed zero cross-tenant IDOR leak.

### `GET /api/v1/billing/usage/overages`
Retrieves overage records and their invoicing status.

### `GET /api/v1/billing/usage/rollover`
Returns active unexpired rollover allowances granted to the account.

## 2. Super Admin Endpoints (`/api/v1/billing/admin/usage` / `/api/super-admin/billing/usage`)
Requires role `SUPER_ADMIN` or `ADMIN`.

| Method | Path | Description |
| :--- | :--- | :--- |
| `POST` | `/periods/close` | Idempotently close a billing period for an account and metric |
| `POST` | `/periods/{id}/recalculate` | Recalculate a period's usage, rollover, and overage |
| `GET` | `/periods/{id}/preview` | Preview recalculation delta without applying changes |
| `GET` | `/overages` | Paginated view of all overages across accounts |
| `POST` | `/overages/{id}/approve` | Approve an overage calculation |
| `POST` | `/overages/{id}/invoice` | Generate authoritative invoice via Module 22 |
| `POST` | `/reconciliation/inspect` | Detect live vs recorded usage discrepancies |
| `POST` | `/reconciliation/{id}/resolve` | Resolve discrepancy with corrective action |
| `GET` | `/policies` | Get overage and rollover policy for a metric |
| `POST` | `/policies` | Upsert overage and rollover policy |
