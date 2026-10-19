# HIRRAPP — RECOMMENDATION ENGINE
## MODULE 03: RECOMMENDATION DATA PERSISTENCE, SCHEMA & REPOSITORIES
### DOCUMENT 04: SECURITY & TENANT ISOLATION SPECIFICATION

---

## 1. Overview

Recommendation interaction data reflects user intent, career aspirations, and recruiter evaluation patterns. Module 03 enforces zero-trust identity derivation, administrative feed exclusion, tenant boundary isolation, and ownership validation across all persistence operations.

---

## 2. Authentication-Derived User Ownership

### A. The Principle of Non-Repudiation
- Client requests never supply the acting `userId` in the payload or query parameters.
- User identity is extracted exclusively from the authenticated Spring Security principal:
  ```java
  Long userId = principal.getId();
  ```
- Any attempt by a caller to query or delete feedback for an unowned `userId` is rejected.

### B. Principal Validation
`RecommendationPersistenceServiceImpl` enforces `validateUserNotAdmin(UserPrincipal principal)` at the start of every public interaction method:
1. Rejects unauthenticated callers (`principal == null || principal.getId() == null`) with `AccessDeniedException`.
2. Rejects administrative roles (`Role.ADMIN` and `Role.SUPER_ADMIN`) with `AccessDeniedException`.

---

## 3. Administrative Exclusion Enforcement

### Threat Model & Compliance
Exposing personalized recommendation feeds or recording algorithmic preference records for platform administrators introduces surveillance risk, unintended ML model skew, and compliance violations.

### Verification in Automated Tests
Verified in `RecommendationPersistenceServiceTest`:
```java
assertThatThrownBy(() -> persistenceService.recordFeedback(adminPrincipal, request))
        .isInstanceOf(AccessDeniedException.class)
        .hasMessageContaining("Administrative accounts (ADMIN / SUPER_ADMIN) are strictly excluded");

assertThatThrownBy(() -> persistenceService.recordFeedback(superAdminPrincipal, request))
        .isInstanceOf(AccessDeniedException.class)
        .hasMessageContaining("Administrative accounts (ADMIN / SUPER_ADMIN) are strictly excluded");
```

---

## 4. Multi-Tenant Organization Isolation

For recruiter candidate recommendations (`CANDIDATES`, `HIRING_ACTIONS`):
- `companyId` is stored alongside feedback where applicable.
- Recruiter evaluations cannot leak across organizational tenant boundaries.
- Requisition-level actions are scoped to the recruiter's active company membership.

---

## 5. Candidate Privacy Protections

- Interaction histories and feedback records never store candidate PII, resumes, contact numbers, or credential metadata.
- Data models store only numeric primary keys (`userId`, `targetId`) and validated categorical enums (`RecommendationCategory`, `FeedbackType`).
