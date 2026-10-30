# Module 26 — Security and Tenant Isolation Report

## 1. Multi-Tenant Isolation Model

Recruitment operations must maintain strict separation between tenants, and candidate data must be shielded against unauthorized visibility or horizontal privilege escalation.

### 1.1 Recruiter and Company Authorization
* All recruiter endpoints (`/api/v1/recruitment/offers/**`) enforce:
  1. Role restriction: `hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')`
  2. Active company membership verification:
     ```java
     companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, permission);
     ```
  3. Tenant matching: If an offer does not belong to the target `companyId`, the operation is aborted with `UnauthorizedException`.

### 1.2 Candidate Privacy & Access Boundaries
* All candidate endpoints (`/api/v1/candidate/offers/**`) enforce:
  1. Principal authentication: `@PreAuthorize("isAuthenticated()")`
  2. Entity ownership verification:
     ```java
     if (!candidate.getId().equals(offer.getCandidateId())) {
         throw new UnauthorizedException("Access denied: offer does not belong to authenticated candidate");
     }
     ```
  3. Document security: Candidates can only stream or download PDFs matching their own candidate ID.

---

## 2. Anti-Tampering & Concurrency Controls

1. **JPA Optimistic Concurrency Control**:
   * Uses `@Version private Long version = 1L;` on `JobOffer`.
   * Prevents lost updates if a candidate accepts an offer at the exact moment a recruiter extends the deadline or attempts withdrawal.
2. **Immutable Audit Trails**:
   * Actions recorded in `job_offer_actions` are append-only.
   * Delivery dispatches recorded in `offer_delivery_attempts` are permanently persisted with timestamps and provider reference IDs.

