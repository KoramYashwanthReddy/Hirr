# HIRRAPP — RECOMMENDATION ENGINE
## MODULE 02: RECOMMENDATION DOMAIN MODELS, DTOs & SHARED CONTRACTS
### DOCUMENT 04: SECURITY AND PRIVACY SPECIFICATION

---

## 1. Overview

Recommendation systems inherently process user preferences, skills, career history, and recruitment pipelines. Module 02 enforces strict boundary controls, zero-trust user identity derivation, multi-tenant company isolation, candidate privacy protection, and administrative feed exclusion across all data models and contracts.

---

## 2. Administrative Exclusion Principle

### A. Threat Model
Administrative and Super Administrative users possess platform-wide surveillance and governance capabilities. Exposing personalized recommendation feeds or recording algorithmic preference profiles for administrative accounts introduces significant compliance risks, role confusion, and unnecessary attack surfaces.

### B. Mandatory Rule
- `ADMIN` and `SUPER_ADMIN` roles are strictly prohibited from receiving or invoking recommendation feeds.
- Recommendation criteria and endpoints must never generate personalized recommendations for administrative roles.
- Administrative workspaces are isolated from recommendation models.

---

## 3. Role-Based Access Matrix for Recommendation Categories

| Category | JOB_SEEKER | RECRUITER | HIRING_MGR | INTERVIEWER | CO_OWNER / ADMIN | ADMIN / SUPER_ADMIN |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| `JOBS` | **YES** | NO | NO | NO | NO | **BLOCKED** |
| `SIMILAR_JOBS` | **YES** | NO | NO | NO | NO | **BLOCKED** |
| `COMPANIES` | **YES** | NO | NO | NO | NO | **BLOCKED** |
| `PEOPLE` | **YES** | **YES** | **YES** | **YES** | **YES** | **BLOCKED** |
| `CANDIDATES` | NO | **YES** | **YES** | NO | **YES** | **BLOCKED** |
| `SKILLS` | **YES** | NO | NO | NO | NO | **BLOCKED** |
| `CAREER_GROWTH` | **YES** | NO | NO | NO | NO | **BLOCKED** |
| `HIRING_ACTIONS` | NO | **YES** | **YES** | NO | **YES** | **BLOCKED** |
| `INTERVIEW_PREPARATION`| **YES** | NO | NO | **YES** | NO | **BLOCKED** |

---

## 4. Candidate Privacy & Data Protection

### A. Elimination of Entity Leaks
In traditional implementations, returning JPA entities causes accidental leakage of sensitive fields:
- `password` hashes
- MFA secrets / two-factor recovery tokens
- Internal account flags and verification tokens
- Personal email addresses and telephone numbers

### B. Module 02 Guarantees
- `CandidateRecommendationDto` exposes only public or authorized recruitment fields (`candidateId`, `fullName`, `headline`, `location`, `yearsOfExperience`, `experienceSummary`, `verifiedSkills`, `matchedSkills`, `availabilityStatus`).
- No password or credential fields exist on any recommendation DTO.
- Tested and verified via `RecommendationMapperTest`:
  ```java
  assertThat(dto.toString()).doesNotContain("candidate@secret.org");
  ```

---

## 5. Security Context & Identity Derivation

1. **No Client-Supplied User IDs:** Request criteria (`RecommendationQueryCriteria`, `JobRecommendationRequest`, `CandidateRecommendationRequest`, `RecommendationFeedbackRequest`) do not allow the client to specify the acting user's ID in request bodies or query params to impersonate another user.
2. **Context Resolution:** The backend controller/service must resolve the active principal strictly via Spring Security's `SecurityContextHolder.getContext().getAuthentication()`.
3. **Tenant Isolation:** For recruiter and hiring manager workflows (`CANDIDATES`, `HIRING_ACTIONS`), the user's `companyId` must be derived from verified organization membership, preventing cross-tenant candidate pipeline access.
