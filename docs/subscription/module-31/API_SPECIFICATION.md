# Module 31: REST API Specification — Organization Billing & Tenant Isolation Engine

## Base Paths
- Customer / Company Portal: `/api/v1/billing/organization/{companyId}`
- Super Admin Operations: `/api/v1/billing/admin/organizations` (and `/api/super-admin/billing/organizations`)

---

## 1. Customer Endpoints

### 1.1 Get Organization Billing Overview
`GET /api/v1/billing/organization/{companyId}/overview`
- **Security**: Requires active `COMPANY_OWNER` or `COMPANY_ADMIN` role in `companyId` (or `SUPER_ADMIN`).
- **Response**: `200 OK`
```json
{
  "companyId": 10,
  "companyName": "Acme Corp",
  "billingAccountId": 501,
  "accountNumber": "BA-COMP-10",
  "accountStatus": "ACTIVE",
  "currency": "INR",
  "callerRole": "COMPANY_OWNER",
  "activeSubscription": {
    "subscriptionId": 801,
    "planId": 5,
    "planName": "Growth Enterprise",
    "planCode": "GROWTH-ENT",
    "status": "ACTIVE",
    "currentPeriodStart": "2026-10-01T00:00:00",
    "currentPeriodEnd": "2026-11-01T00:00:00",
    "autoRenew": true,
    "price": 24999.00,
    "billingInterval": "MONTHLY"
  },
  "billingProfile": { ... },
  "billingMembers": [ ... ],
  "recentInvoices": [ ... ],
  "recentPayments": [ ... ],
  "usageSummaries": [ ... ],
  "availableActions": [
    "CAN_VIEW_OVERVIEW",
    "CAN_VIEW_INVOICES",
    "CAN_UPDATE_PROFILE",
    "CAN_TRANSFER_OWNERSHIP",
    "CAN_MANAGE_SUBSCRIPTION"
  ]
}
```

### 1.2 Get Billing Profile
`GET /api/v1/billing/organization/{companyId}/profile`
- **Response**: `200 OK`

### 1.3 Update Billing Profile
`PUT /api/v1/billing/organization/{companyId}/profile`
- **Request Body**:
```json
{
  "legalCompanyName": "Acme Technologies Private Limited",
  "taxId": "29AAAAA0000A1Z5",
  "taxIdType": "GSTIN",
  "billingContactName": "Finance Department",
  "billingContactEmail": "billing@acme.com",
  "billingContactPhone": "+919876543210",
  "billingAddressLine1": "Tower A, Tech Park",
  "billingAddressLine2": "Outer Ring Road",
  "city": "Bengaluru",
  "stateOrProvince": "Karnataka",
  "postalCode": "560103",
  "countryCode": "IN",
  "currency": "INR",
  "notes": "Corporate head office"
}
```
- **Response**: `200 OK`

### 1.4 Initiate Billing Ownership Transfer
`POST /api/v1/billing/organization/{companyId}/ownership-transfer`
- **Security**: Strictly restricted to `COMPANY_OWNER` or `SUPER_ADMIN`.
- **Request Body**:
```json
{
  "targetOwnerUserId": 104,
  "targetOwnerEmail": "successor@acme.com",
  "reason": "Executive handover"
}
```
- **Response**: `200 OK` (`OwnershipTransferResponseDto`)

### 1.5 Accept Billing Ownership Transfer
`POST /api/v1/billing/organization/{companyId}/ownership-transfer/{transferToken}/accept`
- **Security**: Caller must match `targetOwnerUser` of the transfer request.
- **Response**: `200 OK`

### 1.6 Cancel Billing Ownership Transfer
`POST /api/v1/billing/organization/{companyId}/ownership-transfer/{transferId}/cancel`
- **Security**: Caller must be `COMPANY_OWNER`, initiator, or `SUPER_ADMIN`.

---

## 2. Super Admin Endpoints

### 2.1 Get Organization Directory
`GET /api/v1/billing/admin/organizations/directory?search=&status=&page=0&size=20`
- **Security**: `SUPER_ADMIN` or `ADMIN`.
- **Response**: Paginated list of organizations, associated billing accounts, subscription statuses, and inconsistency flags.

### 2.2 Get Organization Details
`GET /api/v1/billing/admin/organizations/{companyId}/details`
- **Security**: `SUPER_ADMIN` or `ADMIN`.

### 2.3 Run Tenant Ownership Diagnostics
`POST /api/v1/billing/admin/organizations/diagnostics/run`
- **Security**: `SUPER_ADMIN` or `ADMIN`.
- **Response**:
```json
{
  "totalIssuesFound": 2,
  "criticalCount": 1,
  "warningCount": 1,
  "openIssuesCount": 2,
  "issues": [
    {
      "id": 1,
      "companyId": 15,
      "billingAccountId": null,
      "issueCategory": "MISSING_BILLING_ACCOUNT",
      "severity": "CRITICAL",
      "description": "Organization #15 (Beta Corp) has no designated billing account.",
      "remediationSuggestion": "Execute billingAccountService.getOrCreateCompanyAccount(15)",
      "status": "OPEN",
      "detectedAt": "2026-10-18T10:35:00"
    }
  ]
}
```

### 2.4 Resolve Tenant Diagnostic Issue
`POST /api/v1/billing/admin/organizations/diagnostics/{issueId}/resolve`
- **Request Body**:
```json
{
  "resolutionNotes": "Account relationship established manually"
}
```
- **Response**: `200 OK`
