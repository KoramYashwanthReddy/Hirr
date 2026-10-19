# Module 41: Security Diagnostics & Authorization API Specification

## 1. Super Admin Authorization Diagnostics Endpoints

Base URLs:
- `/api/v1/billing/admin/security/authorization`
- `/api/super-admin/billing/security/authorization`

Required Authority:
- `hasAnyRole('ADMIN', 'SUPER_ADMIN')` or `hasAuthority('SUPER_ADMIN')`

---

### 1.1 List & Filter Security Authorization Audits

- **Route**: `GET /audits`
- **Description**: Returns paginated security authorization audits and IDOR detection incidents with multi-dimensional filtering.
- **Query Parameters**:
  - `outcome` (optional): Filter by outcome (e.g. `DENIED_IDOR_ATTEMPT`, `DENIED_UNAUTHORIZED_TENANT`, `ALLOWED_PRIVILEGED_ADMIN`).
  - `resourceType` (optional): Filter by resource type (e.g. `SUBSCRIPTION`, `INVOICE`, `BILLING_ACCOUNT`).
  - `severity` (optional): Filter by severity (`HIGH`, `MEDIUM`, `INFO`).
  - `actorEmail` (optional): Substring search on caller email.
  - `startDate` (optional, ISO-8601): Start datetime (defaults to 90 days ago).
  - `endDate` (optional, ISO-8601): End datetime.
  - `page` (optional, default 0): Page number.
  - `size` (optional, default 20): Page size.
- **Response `200 OK`**:
```json
{
  "success": true,
  "message": "Billing security authorization audits retrieved",
  "data": {
    "content": [
      {
        "id": 105,
        "auditId": "SEC-AUD-72fa5214-3376-4cc3-a258-abf5996483e7",
        "actorUserId": 101,
        "actorEmail": "attacker@competitor.com",
        "action": "ACCESS_INVOICE",
        "resourceType": "INVOICE",
        "resourceId": "702",
        "tenantId": null,
        "outcome": "DENIED_IDOR_ATTEMPT",
        "severity": "HIGH",
        "denialReason": "Invoice owned by user 102",
        "ipAddress": "198.51.100.42",
        "createdAt": "2026-10-18T14:47:09.328"
      }
    ],
    "totalElements": 1,
    "totalPages": 1,
    "number": 0,
    "size": 20
  }
}
```

---

### 1.2 Recent Security Incidents

- **Route**: `GET /recent`
- **Description**: Returns top 50 most recent security authorization events for quick operational triage.
- **Response `200 OK`**:
```json
{
  "success": true,
  "message": "Recent security authorization audits retrieved",
  "data": [
    {
      "id": 105,
      "auditId": "SEC-AUD-72fa5214-3376-4cc3-a258-abf5996483e7",
      "actorEmail": "attacker@competitor.com",
      "action": "ACCESS_INVOICE",
      "outcome": "DENIED_IDOR_ATTEMPT",
      "severity": "HIGH",
      "createdAt": "2026-10-18T14:47:09.328"
    }
  ]
}
```

---

### 1.3 Authorization Metrics Summary

- **Route**: `GET /metrics`
- **Description**: Aggregates security operational metrics and denial category counts.
- **Response `200 OK`**:
```json
{
  "success": true,
  "message": "Billing security audit metrics retrieved",
  "data": {
    "totalEvents": 45,
    "deniedIdorAttempts": 12,
    "deniedUnauthorizedTenants": 5,
    "deniedInsufficientRoles": 8,
    "deniedInsufficientPermissions": 4,
    "allowedPrivilegedAdminOperations": 16,
    "highSeverityIncidents": 29,
    "outcomeBreakdown": {
      "DENIED_IDOR_ATTEMPT": 12,
      "DENIED_UNAUTHORIZED_TENANT": 5,
      "DENIED_INSUFFICIENT_ROLE": 8,
      "DENIED_INSUFFICIENT_PERMISSION": 4,
      "ALLOWED_PRIVILEGED_ADMIN": 16
    }
  }
}
```
