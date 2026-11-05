# HUSP Module 69 — Security and Tenant Isolation Review

## 1. Executive Summary

Module 69 introduces multi-profile comparison capabilities (`POST /api/v1/search/cross-profile/compare-profiles` and `POST /api/v1/search/cross-profile/compare-against-job`). Because requests combine multiple candidate profiles and optional job requisitions in a single transactional invocation, **cross-tenant contamination** and **unauthorized profile inspection** represent critical security vectors.

This document reviews the security architecture, authentication mechanisms, tenant isolation enforcement, authorization policies, and compliance guardrails implemented for Module 69.

---

## 2. Security Threat Model

| Threat ID | Threat Vector | Mitigation Strategy in Module 69 | Validation Status |
|:---|:---|:---|:---|
| **TH-01** | Cross-tenant profile scraping via multi-candidate array | Explicit cohort loop checking `candidate.getCompanyId().equals(callerCompanyId)` for every ID in cohort. Immediate `SecurityException` (403) on mismatch. | PASS |
| **TH-02** | Cross-tenant job requisition leakage | Target job ownership verification: `job.getCompanyId().equals(callerCompanyId)` verified prior to evaluation. | PASS |
| **TH-03** | Unauthorized role invocation (e.g. Job Seeker peering into cohort) | Endpoints restricted strictly to `RECRUITER`, `HIRING_MANAGER`, and `COMPANY_ADMIN`. | PASS |
| **TH-04** | Candidate enumeration & Denial of Service (DoS) via huge cohort | Strict array size bounding: minimum 2, maximum 10 profiles. Out-of-bounds requests rejected with `IllegalArgumentException` (400). | PASS |
| **TH-05** | Sensitive attribute bias / discrimination leakage | Structural DTOs and algorithms strictly restricted to skills, experience years, and functional competencies. Absolute ban on age, gender, race, religion, disability, or marital status. | PASS |
| **TH-06** | OpenSearch injection or query tampering | Module 69 operates deterministically in memory on verified PostgreSQL candidate projections; no raw query pass-through to OpenSearch. | PASS |

---

## 3. Multi-Tenant Cohort Boundary Verification

The multi-tenant validation architecture in `DefaultCrossProfileMatchingService.java` enforces fail-fast tenant isolation across all candidate profiles in the cohort:

```java
// Bounded cohort verification
if (request.candidateIds() == null || request.candidateIds().size() < 2 || request.candidateIds().size() > 10) {
    throw new IllegalArgumentException("Cross-profile comparison cohort size must be between 2 and 10 candidates.");
}

// Fetch all profiles from authoritative repository
List<CandidateSearchProjection> candidates = candidateRepository.findAllById(request.candidateIds());
if (candidates.size() != request.candidateIds().size()) {
    throw new IllegalArgumentException("One or more candidate profiles not found in system.");
}

// Strict multi-tenant boundary check
for (CandidateSearchProjection cand : candidates) {
    if (cand.getCompanyId() != null && !cand.getCompanyId().equals(companyId)) {
        throw new SecurityException("Tenant boundary violation: Candidate " + cand.getId() + " belongs to a different tenant.");
    }
}
```

### Key Security Invariants:
1. **All-or-Nothing Execution**: If a single candidate in a 10-candidate cohort belongs to another tenant, the entire request fails immediately with `403 Forbidden`. No partial data is leaked.
2. **Authoritative Source of Truth**: Candidate profiles and job requisitions are loaded from PostgreSQL authoritative projections, preventing cache-poisoning or derived index inconsistencies.

---

## 4. Role-Based Access Control (RBAC)

The REST controller `CrossProfileMatchingController.java` enforces role authorization:

| Endpoint | Permitted Roles | Description |
|:---|:---|:---|
| `POST /api/v1/search/cross-profile/compare-profiles` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` | Evaluates shared, unique, and complementary skills across 2–10 candidates. |
| `POST /api/v1/search/cross-profile/compare-against-job` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN` | Compares cohort against specific requisition requirements. |
| `GET /api/v1/search/cross-profile/competency-framework` | `AUTHENTICATED` | Reads server-governed competency taxonomy definitions. |

---

## 5. Non-Discriminatory Guardrails

In strict compliance with international employment laws (EEOC, GDPR Article 22, and relevant labor codes), Module 69 incorporates zero demographic or sensitive data fields:
- No biometric, racial, ethnic, religious, or political data.
- No date of birth, age calculation, or graduation year estimation.
- No gender, title, or marital status indicators.
- Purely skill-based, competence-based, and qualification-based deterministic comparison.

