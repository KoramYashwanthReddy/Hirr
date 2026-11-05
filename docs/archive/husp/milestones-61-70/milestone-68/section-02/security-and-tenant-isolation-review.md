# Module 68: Candidate Match Explanation — Security & Tenant Isolation Review

## 1. Security Architecture & Threat Model

Module 68 processes candidate profiles, job requisitions, and recruitment scoring rules. Protecting candidate privacy, enforcing multi-tenant isolation, preventing algorithmic bias, and ensuring administrative authorization are paramount security concerns.

---

## 2. Multi-Tenant Isolation

### 2.1 Requisition and Candidate Boundary Verification
All HUSP data is partitioned by `companyId`. A recruiter or hiring manager operating within Tenant $A$ must never be able to evaluate or inspect candidate profiles or job requisitions belonging to Tenant $B$.

In `DefaultMatchExplanationService`:
```java
// Tenant verification on Job Requisition
if (!job.getCompanyId().equals(principal.getCompanyId())) {
    throw new SecurityException("Access denied: Job requisition belongs to a different tenant");
}

// Tenant verification on Candidate Profile
if (candidate.getCompanyId() != null && !candidate.getCompanyId().equals(principal.getCompanyId())) {
    throw new SecurityException("Access denied: Candidate belongs to a different tenant");
}
```

### 2.2 Cross-Tenant Penetration Prevention
- Attempting to pass `jobId` from Tenant $B$ while authenticated as Tenant $A$ fails immediately with a `SecurityException` prior to any calculation.
- Batch evaluations iterate through candidates and enforce the boundary on every single item in the batch. If any candidate in a batch violates tenant boundaries, the request is rejected.

---

## 3. Role-Based Access Control (RBAC)

Match explanation endpoints are protected by granular role checks:

| Endpoint | Allowed Roles | Description |
| :--- | :--- | :--- |
| `POST /evaluate` | `RECRUITER`, `HIRING_MANAGER`, `ADMIN` | Evaluates match between candidate and job. |
| `POST /batch` | `RECRUITER`, `HIRING_MANAGER`, `ADMIN` | Evaluates cohort up to 50 candidates. |
| `POST /compare` | `RECRUITER`, `HIRING_MANAGER`, `ADMIN` | Compares 2–5 candidates. |
| `GET /config` | `USER`, `RECRUITER`, `HIRING_MANAGER`, `ADMIN` | Reads active scoring configuration weights. |
| `PUT /config` | `ADMIN` only | Updates organization scoring configuration weights. |

Standard candidates and unauthorized external callers receive `403 Forbidden` if attempting to evaluate or modify scoring parameters.

---

## 4. Algorithmic Fairness & Non-Discriminatory Compliance

In compliance with global anti-bias regulations (including EU AI Act, EEOC guidelines, and NYC Local Law 144):

1. **Strict Exclusion of Protected Characteristics**:
   - The data models (`CandidateMatchExplanationResponseDto`, `MatchEvidenceItemDto`, `DimensionScoreDto`) and scoring engine contain **zero** fields or references to:
     - Race or ethnicity
     - Religion or faith
     - Caste or tribe
     - Gender, gender identity, or sexual orientation
     - Age or date of birth
     - Marital or parental status
     - Disability or medical condition
     - Nationality or national origin
2. **Deterministic Grounds**:
   - Scores and eligibility verdicts are calculated strictly against declared requirements on the job requisition (skills, years of experience, degree level, certifications).
   - No behavioral profiling, sentiment analysis, or probabilistic pattern recognition is permitted.
3. **Auditability**:
   - Every score is accompanied by the exact formula string and granular evidence items, allowing complete post-hoc compliance audits.

