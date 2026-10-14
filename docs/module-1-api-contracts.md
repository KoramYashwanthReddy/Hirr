# Module 1: API Contract Document
## HirrApp — Company Verification & Onboarding System

This document details both the **Implemented Endpoints** (Module 1) and the **Planned Endpoints** (scheduled for Modules 2–32).

---

### 1. Implemented Endpoints (Module 1)

#### 1.1 Architecture & Verification Subsystem Telemetry
- **Resource Purpose:** Returns architectural metadata, health status of verification modules, aggregate boundaries, security boundaries, and audit telemetry.
- **Endpoint:** `GET /api/company-verification/architecture-overview`
- **Authentication:** Required (Bearer JWT).
- **Required Roles:** Any authenticated user (`ROLE_COMPANY_OWNER`, `ROLE_COMPANY_ADMIN`, `ROLE_SUPER_ADMIN`).
- **Request Parameters:** None.
- **Success Response (200 OK):**
```json
{
  "moduleName": "Company Verification Domain Architecture & Existing Codebase Audit",
  "moduleCode": "MODULE_1",
  "architectureStatus": "OPERATIONAL",
  "auditDate": "2026-10-14T07:15:00Z",
  "domainAggregates": [
    "COMPANY_IDENTITY", "COMPANY_MEMBERSHIP", "VERIFICATION_CASE",
    "VERIFICATION_STAGE", "VERIFICATION_EVIDENCE", "REVIEW_DECISION",
    "COMMUNICATION", "ACCESS_POLICY", "AUDIT_HISTORY"
  ],
  "securityBoundaries": [
    "AUTHENTICATION_REQUIRED", "COMPANY_MEMBERSHIP_ISOLATION",
    "PRE_APPROVAL_FEATURE_RESTRICTION", "ANTI_SELF_APPROVAL_ENFORCEMENT",
    "ROLE_BASED_REVIEWER_AUTHORITY"
  ],
  "reusableComponentsCount": 11,
  "remediationCount": 2,
  "stageCatalogCount": 6,
  "activeVerificationCasesCount": 0
}
```
- **Error Responses:** `401 Unauthorized`.

---

#### 1.2 Verification Stage Catalog
- **Resource Purpose:** Retrieves the authoritative 6 progressive verification stages, their sequence order, descriptions, and required artifacts.
- **Endpoint:** `GET /api/company-verification/stages/catalog`
- **Authentication:** Required (Bearer JWT).
- **Success Response (200 OK):**
```json
[
  {
    "stageKey": "REGISTRATION",
    "displayName": "Account & Identity Registration",
    "sequenceOrder": 1,
    "required": true,
    "description": "Corporate email verification and primary company owner identity registration."
  },
  {
    "stageKey": "COMPANY_INFORMATION",
    "displayName": "Company Legal Information",
    "sequenceOrder": 2,
    "required": true,
    "description": "Legal company name, trade name, tax identification (PAN/EIN), and incorporation registration number."
  },
  {
    "stageKey": "BUSINESS_PROFILE",
    "displayName": "Business Profile & Operations",
    "sequenceOrder": 3,
    "required": true,
    "description": "Industry sector, company size, registered headquarters address, and operating locations."
  },
  {
    "stageKey": "DOCUMENT_VERIFICATION",
    "displayName": "Statutory Document Verification",
    "sequenceOrder": 4,
    "required": true,
    "description": "Upload and cryptographic verification of Certificate of Incorporation, Tax Registration, and Proof of Address."
  },
  {
    "stageKey": "DOMAIN_VERIFICATION",
    "displayName": "Corporate Domain Ownership",
    "sequenceOrder": 5,
    "required": true,
    "description": "DNS TXT record verification or corporate email domain handshake."
  },
  {
    "stageKey": "FINAL_REVIEW",
    "displayName": "Compliance Officer Final Review",
    "sequenceOrder": 6,
    "required": true,
    "description": "Comprehensive review, background validation, and official approval by Hirr Compliance Team."
  }
]
```

---

#### 1.3 Tenant Company Access Policy
- **Resource Purpose:** Evaluates real-time permissions, pre-approval feature restrictions, and allowed/blocked capabilities for a specific company tenant.
- **Endpoint:** `GET /api/company-verification/access-policy/{companyId}`
- **Authentication:** Required (Bearer JWT).
- **Authorization Check:** Authenticated user must belong to the specified company (`isUserMemberOfCompany`) or have `ROLE_SUPER_ADMIN`.
- **Success Response (200 OK):**
```json
{
  "companyId": 12,
  "companyName": "Acme Corp",
  "verificationStatus": "UNDER_REVIEW",
  "recruitmentFeaturesEnabled": false,
  "statusDescription": "Company is currently under review by Hirr compliance officers. Recruitment actions are locked until approved.",
  "featureStatus": {
    "POST_JOBS": "BLOCKED",
    "INVITE_MEMBERS": "BLOCKED",
    "ACCESS_CANDIDATE_RESUMES": "BLOCKED",
    "SEND_OFFERS": "BLOCKED",
    "CONDUCT_INTERVIEWS": "BLOCKED",
    "VERIFICATION_PORTAL": "ALLOWED",
    "COMPANY_PROFILE_EDIT": "ALLOWED",
    "VIEW_ANALYTICS": "BLOCKED"
  },
  "allowedFeatures": ["VERIFICATION_PORTAL", "COMPANY_PROFILE_EDIT"],
  "blockedFeatures": [
    "POST_JOBS", "INVITE_MEMBERS", "ACCESS_CANDIDATE_RESUMES",
    "SEND_OFFERS", "CONDUCT_INTERVIEWS", "VIEW_ANALYTICS"
  ]
}
```
- **Error Responses:**
  - `401 Unauthorized`: Not logged in.
  - `403 Forbidden`: Authenticated user does not belong to `companyId`.
  - `404 Not Found`: Company not found.

---

#### 1.4 Access Policy Simulation / Evaluation
- **Resource Purpose:** Calculates what features would be enabled or blocked for an arbitrary verification status. Used by onboarding portals and simulators to show users why certain features are locked.
- **Endpoint:** `GET /api/company-verification/access-policy/evaluate?status={status}`
- **Authentication:** Required (Bearer JWT).
- **Query Parameter:** `status` (e.g. `NOT_STARTED`, `SUBMITTED`, `APPROVED`).
- **Success Response (200 OK):** Same schema as Section 1.3 with simulated company context.

---

### 2. Planned API Contracts (Modules 2–32)

| Proposed Endpoint | HTTP Method | Target Module | Purpose & Scope |
| :--- | :--- | :--- | :--- |
| `/api/company-verification/case` | `POST` | Module 2 | Initialize or fetch active verification case for company. |
| `/api/company-verification/case/{caseId}/stages/{stageKey}/submit` | `POST` | Module 3 | Submit specific stage data and trigger automated validation rules. |
| `/api/company-verification/case/{caseId}/documents/upload` | `POST` | Module 4 | Upload statutory evidence document (multipart/form-data) with SHA-256 computation. |
| `/api/company-verification/case/{caseId}/documents/{docId}/download` | `GET` | Module 4 | Generate signed, time-limited download URL for authorized reviewer or company owner. |
| `/api/company-verification/case/{caseId}/dns-challenge` | `POST` | Module 5 | Generate DNS TXT token for corporate domain verification. |
| `/api/company-verification/admin/cases` | `GET` | Module 6 | Reviewer queue (filters: pending review, assigned, priority, SLA countdown). |
| `/api/company-verification/admin/case/{caseId}/assign` | `POST` | Module 6 | Assign case to Hirr compliance reviewer. |
| `/api/company-verification/admin/case/{caseId}/decision` | `POST` | Module 7 | Record formal adjudication (`APPROVE`, `REJECT`, `REQUEST_CHANGES`). |
| `/api/company-verification/case/{caseId}/clarifications` | `POST` | Module 8 | Send clarification messages or submit requested corrections. |
| `/api/company-verification/case/{caseId}/audit-trail` | `GET` | Module 9 | Export tamper-evident audit trail for regulatory compliance. |
