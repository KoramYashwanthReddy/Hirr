# API Contracts — Trust Network

## 1. Employer Verification Endpoints

### 1.1 Submit Verification Request
- **Endpoint**: `POST /api/v1/employer/verification`
- **Auth**: `ROLE_COMPANY_OWNER`, `ROLE_RECRUITER`, `ROLE_ADMIN`
- **Payload**:
```json
{
  "companyId": 101,
  "companyName": "Acme Technologies Inc.",
  "businessRegistrationNumber": "US-EIN-12-3456789",
  "officialWebsite": "https://acme.org",
  "officialEmail": "compliance@acme.org",
  "contactPhone": "+1-555-0199",
  "documentUrl": "https://storage.hyrrapp.internal/verifications/cert-101.pdf",
  "documentType": "CERTIFICATE_OF_INCORPORATION"
}
```
- **Response**: `200 OK` (`EmployerVerificationResponseDto`) with `status = "PENDING_REVIEW"`.

### 1.2 Get Verification Status
- **Endpoint**: `GET /api/v1/employer/verification?companyId=101`
- **Auth**: Authenticated User
- **Response**: `200 OK` (`EmployerVerificationResponseDto`)

---

## 2. Candidate Fraud Reporting Endpoints

### 2.1 Submit Fraud Report
- **Endpoint**: `POST /api/v1/jobs/{jobId}/reports`
- **Auth**: `ROLE_USER` (Candidate)
- **Payload**:
```json
{
  "category": "FEE_OR_PAYMENT_REQUEST",
  "description": "Recruiter asked me to transfer $150 via Western Union for onboarding materials.",
  "evidenceUrl": "https://storage.hyrrapp.internal/evidence/screenshot1.png"
}
```
- **Response**: `200 OK` (`JobFraudReportDto`) with generated `reportCode: "FRD-XXXXXXXX"`.

### 2.2 Get My Submitted Reports
- **Endpoint**: `GET /api/v1/my/job-reports`
- **Auth**: `ROLE_USER`
- **Response**: `200 OK` (`List<JobFraudReportDto>`)

---

## 3. Administrative Moderation & Triage Endpoints

### 3.1 Verification Requests Queue
- **Endpoint**: `GET /api/v1/admin/job-verification-requests?status=PENDING_REVIEW`
- **Auth**: `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`
- **Response**: `200 OK` (`PageResponse<EmployerVerificationResponseDto>`)

### 3.2 Review Verification Decision
- **Endpoint**: `POST /api/v1/admin/job-verification-requests/{requestId}/decision?decision=VERIFIED&notes=Valid`
- **Auth**: `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`
- **Response**: `200 OK` (`EmployerVerificationResponseDto`)

### 3.3 Apply Job Moderation Action
- **Endpoint**: `POST /api/v1/admin/moderation/jobs/{jobId}/decision`
- **Auth**: `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`
- **Payload**:
```json
{
  "action": "ALLOW_PUBLICATION",
  "reason": "Verified corporate documents and confirmed recruiter identity"
}
```
- **Response**: `200 OK` (`JobResponse`)

---

## 4. Public Trust Network Badges in Job API

`GET /api/v1/jobs/{jobId}` and search responses include:
```json
{
  "id": 501,
  "title": "Senior Backend Architect",
  "company": "Acme Corp",
  "status": "ACTIVE",
  "approvalStatus": "APPROVED",
  "employerVerified": true,
  "employerVerificationStatus": "VERIFIED",
  "jobAuthenticityStatus": "VERIFIED",
  "trustBadgeLabel": "Verified Employer & Authenticity Confirmed"
}
```

