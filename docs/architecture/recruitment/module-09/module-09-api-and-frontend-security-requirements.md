# HirrApp Module 09 — API & Frontend Security Requirements

**Document Reference:** `docs/architecture/recruitment/module-09/module-09-api-and-frontend-security-requirements.md`  
**Module ID:** Module 09  
**Module Name:** Recruitment Security, Tenant Isolation & Data Integrity Architecture  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal Application Security Architect & Web Security Specialist  

---

## 1. API Security Architecture & OWASP Top 10 Defenses

All recruitment endpoints canonicalized in Module 08 must implement defense-in-depth protection against the OWASP Top 10 API Security Risks:

```
[ INCOMING API REQUEST ]
         |
         v
[ 1. RateLimitingFilter: Tiered IP & User Throttling (API4: Unrestricted Resource Consumption) ]
         |
         v
[ 2. JwtAuthenticationFilter: Cryptographic Signature & Session Revocation (API2: Broken Authentication) ]
         |
         v
[ 3. TenantContextFilter: Explicit Company Membership Verification (API1: Broken Object Level Authorization) ]
         |
         v
[ 4. Spring Security @PreAuthorize: Role & Capability Enforcement (API5: Broken Function Level Authorization) ]
         |
         v
[ 5. Jakarta Validation @Valid: Strict DTO Whitelisting (API3: Broken Object Property Level Authorization / Mass Assignment) ]
         |
         v
[ 6. Service-Level Resource Ownership & Workflow State Validation ]
         |
         v
[ 7. Dynamic Jackson DTO Serialization: Blind Review & Sensitive Field Masking (Excessive Data Exposure) ]
```

---

## 2. Detailed Threat Analysis & Mitigation Standards

### 2.1 API1: Broken Object Level Authorization (BOLA / IDOR)
- **Vulnerability Vector:** An attacker alters `{id}` in `/api/v1/applications/{id}` to access a candidate application belonging to another user or another corporate tenant.
- **Enforcement Rule:** Every entity retrieval by ID must query through tenant-scoped methods or assert explicit ownership:
  ```java
  applicationRepository.findByIdAndCompanyId(applicationId, activeCompanyId)
      .orElseThrow(() -> new EntityNotFoundException("Application not found"));
  ```
- **Error Semantics & Enumeration Defense:** To prevent attackers from mapping sequential valid IDs across tenants, querying an ID belonging to a different tenant must return **HTTP 404 Not Found** (identical to a non-existent ID) rather than HTTP 403. HTTP 403 is reserved strictly for actions on resources within the user's verified company where their specific role lacks permission.

### 2.2 API3: Mass Assignment & Over-Posting
- **Vulnerability Vector:** A client submits a payload to `PUT /api/v1/applications/{id}` containing `"status": "HIRED"` or `"companyId": 99` to illegally elevate application state or alter ownership.
- **Enforcement Rule:** Entity classes (`JobApplication`, `Interview`, `Offer`) must NEVER be used as `@RequestBody` parameters in controllers. All inputs must use dedicated DTOs with strict whitelisting. Status and stage transitions are completely excluded from general update DTOs and restricted to dedicated workflow RPC endpoints (`POST /pipeline/move`, `POST /decisions`).

### 2.3 API4: Unrestricted Resource Consumption (Rate Limiting & Pagination)
- **Vulnerability Vector:** Scripted scraping of candidate resumes, bulk enumeration of job applicants, or massive pagination requests (`?size=50000`) causing database Denial-of-Service.
- **Enforcement Rules:**
  1. **Strict Page Size Upper Bound:** In all `@GetMapping` endpoints, `size` parameter is capped at `100` via Spring `PageableHandlerMethodArgumentResolver`. If a client requests `size=5000`, the server clamps it to `100`.
  2. **Tiered Rate Limiting (`RateLimitingFilter.java`):**
     - Candidate Application Submissions: Max 5 submissions per hour per user.
     - Resume Downloads: Max 30 downloads per minute per recruiter.
     - Public Requisition Views: Max 120 requests per minute per IP.

### 2.4 Secure File Upload & Pre-Signed URL Download Architecture
- **Vulnerability Vector:** Uploading malicious executables disguised as PDF resumes; unauthorized direct access to candidate CV storage buckets.
- **Enforcement Rules:**
  1. **Upload Validation:** Resumes must be restricted to `application/pdf` and `application/vnd.openxmlformats-officedocument.wordprocessingml.document`. File signatures (magic bytes) must be checked on the server (rejecting renamed `.exe` files). Max file size: 10 MB.
  2. **Storage Isolation:** Uploads are stored in private S3/GCS buckets with zero public read access.
  3. **Pre-Signed Ephemeral Downloads:** Downloads route through an authenticated backend proxy or generate short-lived (15-minute) pre-signed URLs with `Content-Disposition: attachment; filename="sanitized-resume.pdf"`.

---

## 3. Frontend Security Architecture & Trust Boundaries

The HirrApp frontend (`/static/app/`) runs in an untrusted client environment. The following rules govern frontend integration:

### 3.1 UI State != Authorization
- **Fundamental Rule:** Hiding a button (e.g. `style="display:none"` on "Approve Offer") is a user experience convenience, NOT a security control.
- All authorization decisions are authoritatively validated on the backend. Frontend code must gracefully handle HTTP 403 Forbidden responses by rendering user-friendly explanation banners.

### 3.2 Token Storage & Session Lifecycle
- **Storage Strategy:** JWT tokens must be stored in secure, `HttpOnly`, `SameSite=Lax`, `Secure` cookies or in memory (closure state) backed by silent refresh tokens.
- **Logout Cleanliness:** Upon user logout, the frontend must:
  1. Dispatch `POST /api/auth/logout` to add the current JWT to Redis blacklist.
  2. Purge all cached user profiles, permissions, and tenant metadata from `sessionStorage` and `localStorage`.
  3. Disconnect active WebSockets or SSE streams.
  4. Redirect cleanly to `/login.html`.

### 3.3 Browser Console & Telemetry Hygiene
- **Zero Confidential Logging:** Production frontend bundles must strip all `console.log()` statements outputting candidate objects, salary offers, or JWT tokens.
- **Anti-Clickjacking:** All responses emit `X-Frame-Options: DENY` and `Content-Security-Policy: frame-ancestors 'none';` to prevent embedded iframe attacks.

---

**Next Artifact:** `module-09-redis-and-cache-security.md`

