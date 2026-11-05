# Module 38: Threat Model & Attack Surface Analysis

## 1. Threat Modeling Overview

The HirrApp recruitment platform operates as a multi-tenant enterprise system where organizations manage sensitive corporate hiring data (job architectures, compensation bands, executive decisions, candidate resumes, reference checks, and interview scorecards) while candidates interact with application and offer workflows.

This document identifies protected assets, trust boundaries, threat actors, and potential vulnerabilities across the platform.

---

## 2. Assets & Data Classification

| Classification | Asset Description | Potential Impact of Breach |
|:---|:---|:---|
| **Tier 1 — Highly Confidential** | Candidate PII, Compensation details (base, bonus, equity), Executive decision overrides, Background check documents | Severe legal liability (GDPR/DPDP), brand harm, competitive loss |
| **Tier 2 — Confidential** | Interview evaluation notes, Scorecards, Candidate ranking, Rejection reasons | Breach of candidate trust, litigation, internal bias exposure |
| **Tier 3 — Tenant Private** | Tenant analytics, Funnel conversion rates, Hiring velocity, Job posting drafts | Competitive intelligence leakage |
| **Tier 4 — Platform Integrity** | System secrets, JWT signing keys, Outbox events, Consumer inbox idempotency records | System-wide compromise, privilege escalation, data corruption |

---

## 3. Trust Boundaries

```
[ Unauthenticated Internet ]
           │  (Border: TLS, CORS, RateLimitingFilter)
           ▼
[ Public API Endpoints: /api/auth/**, /jobs/** ]
           │  (Border: JwtAuthenticationFilter, HMAC Verification)
           ▼
[ Authenticated User / Candidate Perimeter ]
           │  (Border: TenantContextFilter, Company Membership Resolution)
           ▼
[ Tenant Perimeter (Company Alpha vs. Company Beta) ]
           │  (Border: @PreAuthorize, RBAC, Object-Level Ownership)
           ▼
[ Executive Operations & Internal Services (/internal/**) ]
```

---

## 4. Threat Matrix & Analysis

| Threat ID | Threat Category | Attack Vector | Security Control in HirrApp | Risk Level |
|:---|:---|:---|:---|:---:|
| **THR-01** | BOLA / IDOR | Candidate substituting `offerId` or `caseId` in `/api/v1/candidate/offers/{id}` to access another candidate's offer | Object-level candidate ownership validation (`offer.getCandidateId().equals(user.getId())`) | **High -> Mitigated** |
| **THR-02** | Cross-Tenant Read/Write | Recruiter from Company Beta submitting screening/querying analytics with `companyId=1` | `TenantContextFilter` + `TenantAuthorizationService` rejects requests where user lacks active membership in targeted company (`HTTP 403`) | **Critical -> Mitigated** |
| **THR-03** | Privilege Escalation | Recruiter attempting to approve offer or override hiring decisions via direct API call | Method-level `@PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN')")` | **High -> Mitigated** |
| **THR-04** | JWT Algorithm Tampering | Attacker submitting `alg: none` or RSA-to-HMAC swapped token | `JwtTokenProvider.validateToken()` strictly requires `alg.startsWith("HS")` | **Critical -> Mitigated** |
| **THR-05** | Mass Assignment | Submitting `status=APPROVED` in `JobOfferCreateRequest` to bypass review | Explicit DTO mapping; server-side rules calculate status based on policy | **High -> Mitigated** |
| **THR-06** | Interview Feedback Leak | Candidate attempting to view interviewer scorecards via `/api/v1/interviews/{id}/evaluations` | `InterviewEvaluationEngineImpl.validateTenantAccess()` blocks `Role.USER` with `HTTP 403` | **High -> Mitigated** |
| **THR-07** | Blind Review Bypass | Interviewer reading peer evaluations before submitting their own evaluation | Blind-review filter masks peer scores until own submission is `SUBMITTED` | **Medium -> Mitigated** |
| **THR-08** | Unhandled Status Error | `ResponseStatusException(403)` falling through to `500 Internal Server Error` | Dedicated `@ExceptionHandler(ResponseStatusException.class)` in `GlobalExceptionHandler` | **Medium -> Resolved** |
| **THR-09** | Cache Poisoning / Leak | Tenant A accessing cached analytics of Tenant B | All cache keys strictly prefixed with `hirr:recruitment:v1:tenant:{id}:` | **High -> Mitigated** |
| **THR-10** | Path Traversal in Downloads | Injected filename in document preview/download | `originalFilename.replaceAll("[^a-zA-Z0-9._-]", "_")` sanitizes filenames | **Medium -> Mitigated** |

