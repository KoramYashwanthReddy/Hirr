# Security & Privacy — Offer Confidentiality & Candidate Isolation

## 1. Candidate Ownership Enforcement

Every operation involving employment offers (`JobOffer`) and saved comparisons (`CandidateSavedComparison`) executes strict server-side authorization:

```java
// 1. Resolve authenticated candidate
User candidate = userRepository.findByEmail(candidateEmail)
        .orElseThrow(() -> new UnauthorizedException("Candidate account not found"));

// 2. Enforce offer ownership
if (!candidate.getId().equals(offer.getCandidateId())) {
    throw new UnauthorizedException("Access denied: Employment offer does not belong to authenticated candidate");
}

// 3. Enforce saved comparison ownership
if (!candidate.getId().equals(comparison.getCandidateId())) {
    throw new UnauthorizedException("Access denied: saved comparison does not belong to authenticated candidate");
}
```

---

## 2. Cross-Tenant & Cross-Candidate Protections

1. **Manipulated Offer Identifiers**:
   A candidate attempting to guess another candidate's offer ID (e.g. `offerId = 999`) receives `401 Unauthorized` / `403 Forbidden`. No compensation details are leaked.
2. **Employer & Recruiter Isolation**:
   Recruiters and employers cannot access candidate comparison workspaces or read candidate private notes.
3. **No Offer Leaks in Public Endpoints**:
   Public job detail endpoints (`GET /api/v1/jobs/{id}`) only serialize public advertised fields (`isSalaryDisclosed`, `salaryMin`, `salaryMax`) and never expose candidate offer records.

---

## 3. Privacy & Sensitive Data Handling

- **No Sensitive Logs**:
   Salary values and offer terms are never logged in plain text within application log streams. Audit logs record entity IDs and high-level actions only (`SALARY_COMPARISON_SAVED`).
- **Data Minimization**:
   Saved comparisons do not duplicate private offer terms in persistent storage; only canonical IDs are stored.

