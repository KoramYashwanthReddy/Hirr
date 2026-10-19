# MODULE 01 — HIRRAPP RECOMMENDATION ENGINE ROLE & PERMISSION MATRIX

**Platform:** HirrApp Enterprise Recruitment & Career Management Platform  
**Module:** 01 — Recommendation Engine Architecture & Existing Codebase Audit  
**Status:** COMPLETE (Audited & Verified)  
**Author:** Application Security & Access Governance Review  
**Date:** October 2026  

---

## 1. Overview & Governance Objectives

This document establishes the precise authorization boundaries, permitted recommendation categories, tenant isolation rules, and privacy protections governing the HirrApp Recommendation Engine.

Authorization is governed by two complementary structures in HirrApp:
1. **Global Platform Roles:** Defined in [Role.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/auth/entity/Role.java) (`USER`, `ADMIN`, `SUPER_ADMIN`, `MODERATOR`).
2. **Company Multi-Tenant Roles:** Defined in [CompanyRole.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/entity/CompanyRole.java) (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`).

A core architectural tenet of HirrApp is that **recommendation feeds must serve real business and career objectives**. Platform administrators who manage system health, configuration, and compliance have no operational role in job seeking or requisition recruitment.

---

## 2. Master Role-to-Category Access Matrix

| Role Identifier | Permitted Recommendation Categories | Tenant / Ownership Scope | Required Spring Security Authority | Explicit Exclusions & Constraints |
| :--- | :--- | :--- | :--- | :--- |
| **USER** *(Job Seeker)* | `JOBS`<br/>`SIMILAR_JOBS`<br/>`COMPANIES`<br/>`PEOPLE`<br/>`RECRUITERS`<br/>`SKILLS` | Self-owned only (`user_id = principal.id`). Global public jobs and companies. | `hasRole('USER')` | **STRICTLY EXCLUDED** from `CANDIDATES`, `TALENT_POOLS`, `HIRING_ACTIONS`, and `INTERVIEWS` evaluation recommendations. |
| **RECRUITER** | `CANDIDATES`<br/>`TALENT_POOLS`<br/>`SIMILAR_CANDIDATES`<br/>`HIRING_ACTIONS`<br/>`PEOPLE` | Company-scoped. Restricted strictly to authorized active company membership (`company_id`). | `hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER')` | Cannot view candidate recommendations for competing companies. Cannot view private candidate profiles without application consent. |
| **HIRING_MANAGER** | `CANDIDATES`<br/>`HIRING_ACTIONS`<br/>`INTERVIEW_PREPARATION` | Department / Requisition-scoped within authorized company context. | `hasAnyRole('HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER')` | Limited to requisitions matching departmental assignments. Excluded from cross-company talent pools. |
| **COMPANY_ADMIN** | `CANDIDATES`<br/>`TALENT_POOLS`<br/>`HIRING_ACTIONS`<br/>`RECRUITER_PRODUCTIVITY` | Full company-wide scope across all requisitions and departments. | `hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER')` | Bound by company tenant boundary. |
| **COMPANY_OWNER** | `CANDIDATES`<br/>`TALENT_POOLS`<br/>`HIRING_ACTIONS`<br/>`RECRUITER_PRODUCTIVITY`<br/>`ORGANIZATION_GROWTH` | Full enterprise organizational scope. | `hasRole('COMPANY_OWNER')` | Bound by company tenant boundary. |
| **INTERVIEWER** | `INTERVIEW_PREPARATION`<br/>`EVALUATION_GUIDANCE`<br/>`SCHEDULE_OPTIMIZATION` | Assigned interview sessions only. | `hasAnyRole('INTERVIEWER', 'RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER')` | Excluded from unassigned job candidates and broad talent pool discovery. |
| **ADMIN** | **NONE** *(Excluded)* | Platform-wide administration. | N/A (Excluded from Rec Feeds) | **STRICTLY EXCLUDED** from personalized recommendation feeds. Allowed only aggregate operational health and analytics. |
| **SUPER_ADMIN** | **NONE** *(Excluded)* | Platform-wide root governance. | N/A (Excluded from Rec Feeds) | **STRICTLY EXCLUDED** from personalized recommendation feeds. Allowed only aggregate operational health and analytics. |
| **MODERATOR** | **NONE** *(Excluded)* | Content and compliance moderation. | N/A (Excluded from Rec Feeds) | **STRICTLY EXCLUDED** from personalized recommendation feeds. |

---

## 3. Mandatory Administrative Exclusion Governance

### 3.1 Architectural Rationale
`SUPER_ADMIN` and `ADMIN` roles manage the HirrApp platform infrastructure, database health, billing policies, OAuth providers, and audit security logs. Exposing recommendation feeds (such as "Jobs you may like" or "Candidates matching your requisition") to administrative accounts creates several severe engineering risks:
1. **Pollution of Recommendation Analytics:** Admin exploratory clicks skew machine-learning and heuristic score distributions.
2. **Confidentiality Breaches:** Administrators do not have legitimate hiring-manager or candidate relationships and must not bypass tenant visibility boundaries under the guise of discovery feeds.
3. **UI Contamination:** Admin dashboards (`/app/admin`, `/app/superadmin`) are purpose-built for diagnostics, telemetry, and moderation; recommendation widgets would clutter critical diagnostic interfaces.

### 3.2 Enforcement Mechanism
Administrative exclusion is enforced at both the security filter and service orchestration layers:

```java
// Pre-authorization check on recommendation controllers
@PreAuthorize("hasRole('USER') and !hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public ResponseEntity<ApiResponse<PageResponse<JobRecommendationDto>>> getJobRecommendations(...) { ... }

// Recruiter discovery endpoint
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER') and !hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public ResponseEntity<ApiResponse<PageResponse<CandidateRecommendationDto>>> getCandidateRecommendations(...) { ... }
```

If an administrator invokes a recommendation endpoint directly via REST API or developer console:
* **HTTP Response Code:** `403 Forbidden`
* **Error Response Body:**
  ```json
  {
    "success": false,
    "message": "Access denied: Platform administrators are excluded from personalized recommendation feeds",
    "errorCode": "RECOMMENDATION_ADMIN_EXCLUDED",
    "timestamp": "2026-10-17T00:30:00Z"
  }
  ```

---

## 4. Multi-Tenant Company Isolation Rules

For recruiter-facing recommendation categories (`CANDIDATES`, `TALENT_POOLS`, `HIRING_ACTIONS`):
1. **Context Resolution:** The user's active company is derived strictly from [CompanyMemberRepository.findByUserId](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/repository/CompanyMemberRepository.java).
2. **Explicit Company Parameter Verification:** If a request includes `?companyId=101`, the system checks:
   ```java
   boolean isMember = companyMemberRepository.findByUserId(userPrincipal.getId()).stream()
       .anyMatch(m -> m.getCompany().getId().equals(explicitCompanyId) && m.getStatus() == CompanyMemberStatus.ACTIVE);
   if (!isMember) {
       throw new UnauthorizedException("Access denied: You do not have an active membership in company " + explicitCompanyId);
   }
   ```
3. **Requisition Ownership:** Candidate recommendations tied to a requisition (`jobId`) verify that the `JobPosting` belongs to the recruiter's company (`jobPosting.getCompanyId().equals(targetCompanyId)`).

---

## 5. Candidate Privacy & Consent Rules

1. **Public Visibility Switch:**
   * In [UserProfile.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserProfile.java), candidates control `publicVisibility: Boolean`.
   * If `publicVisibility == false`, the candidate is **completely filtered out** of recruiter candidate discovery feeds.
   * *Exception:* If the candidate has explicitly submitted an active [JobApplication](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/application/entity/JobApplication.java) to that specific company, they remain visible to that company's recruiters within the application pipeline.
2. **Mutual Block Filtering:**
   * Queries against [BlockRepository](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/follow/repository/BlockRepository.java) check both `findBlockedTargetIds` and `findBlockerActorIds`.
   * Neither the blocker nor the blocked entity will ever be suggested to one another.
3. **Anonymized Salary & Notice Period Matching:**
   * Candidate `expectedSalary` and `noticePeriod` are evaluated within the matching engine for score calculation, but exact expected compensation is not disclosed on recommendation preview cards unless authorized by the candidate's visibility settings (`user_job_preferences.visibility`).

---

## 6. Audit & Access Verification Checkpoints

1. Every recommendation query logs the requesting `userId`, `role`, `companyId`, `category`, `resultCount`, and `correlationId`.
2. Any unauthorized attempt to query cross-tenant candidates or admin bypass triggers a security audit event in `super_admin_audit_logs`.
