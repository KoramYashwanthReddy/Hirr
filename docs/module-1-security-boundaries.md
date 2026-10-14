# Module 1: Security Boundary Document
## HirrApp — Company Verification & Onboarding System

This document specifies the threat model, security boundaries, and authorization controls implemented in Module 1 and enforced across the verification lifecycle.

---

### 1. Architectural Security Principles

```
+-----------------------------------------------------------------------------------+
|                            APPLICATION SECURITY BOUNDARIES                        |
+-----------------------------------------------------------------------------------+

 1. IDENTITY & AUTHENTICATION
    Bearer JWT -> Stateless UserPrincipal -> Role Resolution
    [BLOCKS UNLOGGED/ANONYMOUS REQUESTS]

 2. TENANT MEMBERSHIP & DATA ISOLATION (ANTI-IDOR)
    Authenticated User ID + Target Company ID -> CompanyMemberRepository Lookup
    [PREVENTS CROSS-TENANT DATA HARVESTING]

 3. PRE-APPROVAL FEATURE RESTRICTIONS
    Company Verification Status -> CompanyAccessPolicyService
    - If status != APPROVED / VERIFIED:
      -> POST_JOBS (BLOCKED - 400 Bad Request)
      -> SEND_OFFERS (BLOCKED - 400 Bad Request)
      -> ACCESS_RESUMES (BLOCKED - 403 Forbidden)
      -> VERIFICATION_PORTAL (ALLOWED)
    [PREVENTS UNVERIFIED BAD ACTORS FROM PUBLISHING FAKE JOBS]

 4. ANTI-SELF-APPROVAL ENFORCEMENT
    Verification Reviewer Decision -> Must possess ROLE_SUPER_ADMIN or REVIEWER
    Company Owner / Member cannot approve own case.
    [PREVENTS PRIVILEGE ESCALATION BY FRAUDULENT RECRUITERS]

 5. EVIDENCE ASSET INTEGRITY & PRIVATE STORAGE
    Documents stored off-database with SHA-256 hash, virus scanning, and authenticated streaming.
    [PREVENTS MALWARE INFECTION & UNAUTHORIZED DISCLOSURE]
```

---

### 2. Multi-Tenant Isolation & IDOR Protection

#### The Threat
An authenticated Company Owner of Company A might attempt to access `/api/company-verification/access-policy/99` where `99` belongs to Company B.

#### Enforced Control
In `CompanyAccessPolicyServiceImpl.java`:
```java
if (!isUserMemberOfCompany(user.getId(), companyId) && !isSuperAdmin(user)) {
    throw new AccessDeniedException("User is not authorized to access access policy for company id: " + companyId);
}
```
`CompanyMemberRepository.findByCompanyIdAndUserId(companyId, userId)` verifies valid tenant membership before returning any data. If not found, a `403 Forbidden` (`AccessDeniedException`) is thrown immediately.

---

### 3. Pre-Approval Feature Lockdown

#### The Threat
A fraudulent recruiter creates an account, passes basic email registration, and immediately starts posting phishing job listings or collecting candidate resumes without undergoing legal entity verification.

#### Enforced Control
`CompanyAccessPolicyService.enforceRecruitmentAccess(companyId)` is called directly in core business logic (e.g. `CompanyJobServiceImpl.createJob`):
```java
public void enforceRecruitmentAccess(Long companyId) {
    CompanyAccessPolicyDto policy = getAccessPolicy(companyId);
    if (!policy.isRecruitmentFeaturesEnabled()) {
        throw new BadRequestException("Recruitment actions are restricted for company: " 
            + policy.getCompanyName() + ". Current verification status: " 
            + policy.getVerificationStatus() + ". Reason: " + policy.getStatusDescription());
    }
}
```
Even if an attacker manipulates clientside JavaScript or calls REST endpoints directly via `curl` / Postman, the backend database write is blocked with an explicit error.

---

### 4. Reviewer Authority & Anti-Self-Approval

#### The Threat
A company owner attempts to invoke review decision endpoints to approve their own company.

#### Enforced Control
- Admin and review endpoints are protected with `@PreAuthorize("hasRole('SUPER_ADMIN') or hasAuthority('VERIFICATION_REVIEWER')")`.
- In `AdminVerificationService`, the reviewer's user ID is compared against the company's owner and members:
  ```java
  if (companyMemberRepository.existsByCompanyIdAndUserId(caseEntity.getCompanyId(), reviewerUser.getId())) {
      throw new SecurityException("Anti-Self-Approval Violation: Reviewers cannot review or adjudicate verification cases for companies where they are members.");
  }
  ```

---

### 5. Document Upload & Evidence Security
- **MIME Type Whitelist:** Restricted to `application/pdf`, `image/png`, `image/jpeg`. Executable binaries (`.exe`, `.sh`, `.bat`) and script-bearing archives (`.zip`, `.tar`) are rejected.
- **Size Bounds:** Max 10MB per document.
- **Cryptographic Hashing:** Every uploaded file is hashed using SHA-256 upon ingestion and recorded in `verification_documents.file_hash_sha256`.
- **Virus Scanning:** Uploads pass through `ClamAvScannerService` or sandbox analysis before validation status is set to `VERIFIED`.
- **Private Storage:** Files are stored in private S3 buckets or local secure volumes using randomized UUID storage keys. Never accessible via public URLs.
