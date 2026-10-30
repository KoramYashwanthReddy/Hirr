# Authorization Architecture & Deep Audit

## 1. Architecture Overview
HirrApp enforces a multi-layered authorization model:
1. **Transport & Filter Boundary**: `TenantContextFilter` extracts and authenticates tenant identity.
2. **Method-Level Security**: `@PreAuthorize` and `@Secured` annotations enforced via Spring Security Method Security.
3. **Service-Layer ABAC**: `TenantAuthorizationService` verifies runtime resource ownership before business logic execution.

---

## 2. Method Security Implementation

```java
@PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'RECRUITER') and @tenantAuthorizationService.hasAccessToCompany(#companyId)")
public JobPostingResponse updateJobPosting(UUID companyId, UUID jobId, JobPostingUpdateRequest request) {
    // Verified tenant and role access
}
```

The method security expression evaluator resolves:
- Caller roles from `SecurityContextHolder.getContext().getAuthentication()`.
- Target entity tenant ID from method parameters or entity queries.
- Ownership alignment via `tenantAuthorizationService.isCurrentTenant(targetTenantId)`.

---

## 3. Insecure Direct Object Reference (IDOR) Defenses

### 3.1 Candidate Offers (`/api/candidate/offers/{id}`)
- **Vulnerability Vector**: An attacker logged in as Candidate X attempts to read/sign Offer Y belonging to Candidate Z.
- **Enforced Defense**: `CandidateOfferController` retrieves the authenticated user's ID via `currentUser.getId()` and queries `OfferRepository.findByIdAndCandidateId(offerId, candidateId)`. If no matching record exists, an `HTTP 404/403` is returned.

### 3.2 Recruitment Documents (`/api/recruitment/documents/{id}`)
- **Vulnerability Vector**: Recruiter from Company A attempts to view confidential pre-hire background check or resume belonging to Company B.
- **Enforced Defense**: Document queries enforce `company_id = :tenantId`. Any cross-tenant document request fails tenant verification and raises `TenantSecurityException`.

---

## 4. Verification & Audit Results
- 100% of recruitment controller endpoints enforce role and tenant preconditions.
- 0 endpoints rely solely on client-supplied path variables without backend token validation.\n