# Module 33: Role-Based Billing Permissions & Delegated Administration - API Specification

## Base URLs
- **Customer / Organization Admin**: `/api/v1/billing/company/{companyId}/permissions`
- **Platform Super Admin**: `/api/v1/billing/admin/permissions` & `/api/super-admin/billing/permissions`

---

## 1. Customer & Organization Admin Endpoints

### 1.1 Retrieve Billing Permission Catalog
- **Path**: `GET /api/v1/billing/company/{companyId}/permissions/catalog`
- **Security**: Authenticated user with company access.
- **Success Response (200 OK)**:
```json
{
  "success": true,
  "message": "Billing permission catalog retrieved",
  "data": [
    {
      "permission": "BILLING_INVOICE_VIEW",
      "category": "Visibility",
      "description": "View organization invoices and statements",
      "highRisk": false
    },
    {
      "permission": "BILLING_SUBSCRIPTION_CHANGE",
      "category": "Subscription Operations",
      "description": "Switch subscription plan tier or interval",
      "highRisk": true
    }
  ]
}
```

### 1.2 Inspect Effective Billing Permissions
- **Path**: `GET /api/v1/billing/company/{companyId}/permissions/effective?userId={optional}`
- **Security**: Self inspection or caller with `BILLING_PERMISSIONS_VIEW`.
- **Success Response (200 OK)**:
```json
{
  "success": true,
  "message": "Effective billing permissions retrieved",
  "data": {
    "companyId": 100,
    "companyName": "Acme Corp",
    "userId": 3,
    "userEmail": "recruiter@acme.com",
    "memberRole": "RECRUITER",
    "isCompanyOwner": false,
    "isPlatformAdmin": false,
    "permissions": [
      "BILLING_INVOICE_VIEW",
      "BILLING_INVOICE_DOWNLOAD"
    ],
    "activeDelegatedAssignments": [
      {
        "id": 1,
        "permission": "BILLING_INVOICE_VIEW",
        "status": "ACTIVE",
        "grantedByEmail": "owner@acme.com",
        "expiresAt": "2026-12-31T23:59:59"
      }
    ]
  }
}
```

### 1.3 List Delegated Assignments
- **Path**: `GET /api/v1/billing/company/{companyId}/permissions/assignments?status={ACTIVE|REVOKED|EXPIRED}&memberId={optional}`
- **Security**: Requires `BILLING_PERMISSIONS_VIEW`.
- **Success Response (200 OK)**: Returns list of `BillingPermissionAssignmentDto`.

### 1.4 Grant Delegated Permissions
- **Path**: `POST /api/v1/billing/company/{companyId}/permissions/assignments`
- **Security**: Requires `BILLING_PERMISSIONS_MANAGE`.
- **Request Body**:
```json
{
  "companyMemberId": 30,
  "permissions": [
    "BILLING_INVOICE_VIEW",
    "BILLING_INVOICE_DOWNLOAD"
  ],
  "expiresAt": "2026-12-31T23:59:59",
  "reason": "Delegate finance invoice management to accounting specialist"
}
```
- **Success Response (201 Created)**: Returns list of created `BillingPermissionAssignmentDto`.

### 1.5 Revoke Delegated Permission
- **Path**: `POST /api/v1/billing/company/{companyId}/permissions/assignments/{assignmentId}/revoke`
- **Security**: Requires `BILLING_PERMISSIONS_MANAGE`.
- **Request Body**:
```json
{
  "reason": "Role transition to engineering team"
}
```
- **Success Response (200 OK)**: Returns success response.

### 1.6 View Billing Authorization Audit Logs
- **Path**: `GET /api/v1/billing/company/{companyId}/permissions/audit-logs`
- **Security**: Requires `BILLING_AUDIT_VIEW`.
- **Success Response (200 OK)**: Returns list of immutable `BillingPermissionAuditLogDto` entries.

---

## 2. Platform Super Admin Oversight Endpoints

### 2.1 Delegated Administrators Directory
- **Path**: `GET /api/v1/billing/admin/permissions/delegates?search={q}&hasHighRisk={bool}&page=0&size=20`
- **Security**: Platform Super Admin (`hasRole('ADMIN')`).

### 2.2 Inspect User Effective Permissions
- **Path**: `GET /api/v1/billing/admin/permissions/company/{companyId}/effective/{userId}`
- **Security**: Platform Super Admin.
