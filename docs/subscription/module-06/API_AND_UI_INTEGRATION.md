# HirrApp Subscription Platform — Module 06: API and UI Integration

## 1. Customer & Tenant Self-Service Endpoints (`/api/v1/billing/account`)

All customer-facing endpoints are protected with `@PreAuthorize("isAuthenticated()")` and enforce strict server-side tenant checks:

### 1. `GET /api/v1/billing/account/me`
- **Description**: Returns the authenticated individual user's personal billing account. Automatically provisions the account from `User` entity if it does not yet exist.
- **Response**: `200 OK` with `BillingAccountDto`.

### 2. `GET /api/v1/billing/account/company/{companyId}`
- **Description**: Returns the billing account for the specified company.
- **Security Check**: Enforces `COMPANY_OWNER` or `COMPANY_ADMIN` company membership. Non-member or non-admin roles receive `403 Forbidden`.
- **Response**: `200 OK` with `BillingAccountDto`.

### 3. `GET /api/v1/billing/account/{accountId}`
- **Description**: Retrieves billing account details by internal ID.
- **Security Check**: Verified against caller's individual user ID or company membership.
- **Response**: `200 OK` with `BillingAccountDto`.

### 4. `PUT /api/v1/billing/account/{accountId}`
- **Description**: Updates billing contact information (`billingName`, `billingEmail`, `billingPhone`, `billingAddress`, `taxId`).
- **Security Check**: Verified caller has billing management privileges.
- **Response**: `200 OK` with updated `BillingAccountDto`.

### 5. `GET /api/v1/billing/account/{accountId}/subscriptions`
- **Description**: Lists all active and historical subscriptions scoped strictly to this account.
- **Response**: `200 OK` with `List<SubscriptionEntity>`.

### 6. `GET /api/v1/billing/account/{accountId}/invoices`
- **Description**: Lists all historical tax invoices scoped strictly to this account.
- **Response**: `200 OK` with `List<InvoiceEntity>`.

### 7. `GET /api/v1/billing/account/{accountId}/invoices/{invoiceId}`
- **Description**: Retrieves a single invoice with strict cross-tenant verification (IDOR protection).
- **Security Check**: Verifies caller owns the account AND the invoice belongs to this account.
- **Response**: `200 OK` with `InvoiceEntity`.

### 8. `GET /api/v1/billing/account/{accountId}/members`
- **Description**: Lists authorized billing users and indicates their permission levels (`canManageBilling`, `canViewInvoices`).
- **Response**: `200 OK` with `List<BillingMemberDto>`.

---

## 2. Super Admin Endpoints (`/api/super-admin/billing/accounts`)

Protected with `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")`:
1. `GET /api/super-admin/billing/accounts`: Filterable list of all billing accounts (`type`, `status`, `search`).
2. `GET /api/super-admin/billing/accounts/{id}`: Detailed view of a billing account.
3. `POST /api/super-admin/billing/accounts/reconcile`: Safely runs zero-fake-ownership legacy reconciliation across subscriptions and invoices.
