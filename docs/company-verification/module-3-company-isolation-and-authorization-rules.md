# Module 3 — Company Isolation and Authorization Rules

## Multi-Tenant Security Architecture
Tenant isolation is enforced strictly on the server side using authenticated session credentials and trusted `CompanyMember` bindings. Frontend-supplied claims of company ownership or tenant identity are never trusted.

---

## Authorization Enforcement Matrix

| Actor Role | Verification Case Access | Evidence Metadata Access | Review Adjudication | Workflow History | Reopen Workflow |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **COMPANY_OWNER** | Own company case only | Own company documents only | Read-only (Applicant feedback only) | Own company transition events | Forbidden (403) |
| **COMPANY_ADMIN** | Own company case only | Own company documents only | Read-only (Applicant feedback only) | Own company transition events | Forbidden (403) |
| **COMPANY_MEMBER** | Forbidden / Scoped read | Forbidden / Scoped read | Forbidden (403) | Forbidden / Scoped read | Forbidden (403) |
| **SUPER_ADMIN** | Global access | Global access | Authorized | Global immutable audit log | Authorized with mandatory reason |
| **COMPLIANCE_REVIEWER** | Global queue access | Global access | Authorized (Anti-Self-Approval applied) | Global audit log | Authorized |

---

## Core Security Rules

### 1. Trusted Tenant Membership Validation
Every tenant-facing endpoint checks:
```java
private void validateTenantAccess(Long companyId, User user) {
    if (user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.ADMIN) {
        return;
    }
    boolean isMember = companyMemberRepository.existsByCompanyIdAndUserId(companyId, user.getId());
    if (!isMember) {
        throw new AccessDeniedException("Access Denied: You are not authorized for company ID: " + companyId);
    }
}
```

### 2. Company-Scoped Repository Methods
Repositories enforce tenant isolation by requiring `company_id` in queries:
- `findByIdAndCompanyId(Long id, Long companyId)`
- `findByCaseNumberAndCompanyId(String caseNumber, Long companyId)`
- `findByVerificationCaseCompanyIdOrderByUploadedAtDesc(Long companyId)`
- `findByIdAndVerificationCaseCompanyId(Long id, Long companyId)`
- `findByVerificationCaseCompanyIdOrderByCreatedAtDesc(Long companyId)`

If User A from Company 1 attempts to request an evidence document or review note belonging to Company 2, the query evaluates `WHERE id = :id AND company_id = :comp1` and returns `Optional.empty()`, producing an immediate 404/403.

### 3. Anti-Self-Approval Enforcement
A compliance officer who is also an active member of an organization cannot review, adjudicate, or approve their own company's verification case:
```java
if (companyMemberRepository.existsByCompanyIdAndUserId(vCase.getCompany().getId(), reviewer.getId())) {
    throw new SecurityException("Anti-Self-Approval Enforcement: You are an active member of this organization and cannot review or adjudicate this verification case.");
}
```

### 4. Separation of Internal Notes and Applicant Feedback
Internal deliberations (`internal_notes`) in `VerificationReview` are strictly stripped from DTOs returned to Company Owners, who only see `applicant_feedback` and official stage status.
