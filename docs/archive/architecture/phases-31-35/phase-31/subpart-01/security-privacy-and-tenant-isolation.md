# Module 31 — Security, Privacy and Tenant Isolation

## 1. Security Architecture & Threat Model

The recommendation service processes sensitive personal background information (resumes, skills, employment histories) and confidential business recruitment data (interview scorecards, candidate evaluations, offer compensation packages).

The security architecture enforces four non-negotiable boundaries:
1. **Tenant Isolation**: Recruiters cannot discover candidates or view hiring actions outside their active company membership.
2. **Confidentiality of Evaluations**: Interview scorecards and internal hiring feedback are never exposed to candidates.
3. **Candidate Privacy**: Candidates with `ProfileVisibilityMode.PRIVATE` or who have disabled recruiter signals are excluded from candidate discovery searches.
4. **Administrative Exclusion**: Administrative accounts (`ROLE_ADMIN`, `ROLE_SUPER_ADMIN`) are barred from personalized candidate interaction feeds to prevent feed contamination.

---

## 2. Multi-Tenant Authorization Rules

All recruiter endpoints in `CandidateDiscoveryController` and `HiringActionRecommendationController` enforce tenant checks:

```java
public void assertCompanyRecruiterAccess(UserPrincipal principal, Long companyId) {
    if (principal.getRole() == Role.SUPER_ADMIN) {
        return; // Super admin platform oversight
    }

    List<CompanyMember> memberships = companyMemberRepository.findByUserId(principal.getId()).stream()
            .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
            .filter(m -> m.getCompany().getId().equals(companyId))
            .toList();

    if (memberships.isEmpty()) {
        throw new AccessDeniedException("User is not an active recruiter or administrator of company: " + companyId);
    }
}
```

### RBAC Matrix

| Endpoint | Permitted Roles | Scoping Enforcement |
| :--- | :--- | :--- |
| `GET /api/v1/recommendations/candidate/*` | `ROLE_USER` | Scoped strictly to `principal.getId()` |
| `POST /api/v1/recommendations/candidate/match/evaluate` | `ROLE_USER`, `ROLE_RECRUITER` | Candidates can only evaluate their own ID; recruiters require company membership |
| `GET /api/v1/recommendations/hiring-actions` | `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_COMPANY_ADMIN` | Scoped to active company membership |
| `GET /api/v1/recommendations/candidates` | `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_COMPANY_ADMIN` | Scoped to active company membership & `ADVANCED_SCREENING` |

---

## 3. Privacy & Fairness Invariants

### Exclusion of Sensitive Personal Attributes
HirrApp's scoring engine strictly excludes:
- Gender, sex, sexual orientation
- Race, ethnicity, nationality, caste
- Age, date of birth (only total experience years calculated from employment history are evaluated)
- Religion, political affiliation
- Disability status, medical history
- Marital status, parental status

### Anti-IDOR (Insecure Direct Object Reference) Protection
- A candidate attempting to query `/api/v1/recommendations/candidate/insights?userId=999` is rejected; the endpoint derives candidate identity strictly from the cryptographically verified JWT token (`@AuthenticationPrincipal UserPrincipal principal`).

