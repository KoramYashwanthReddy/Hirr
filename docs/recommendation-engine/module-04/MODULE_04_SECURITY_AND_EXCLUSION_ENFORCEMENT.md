# HIRRAPP — RECOMMENDATION ENGINE
## MODULE 04: SECURITY, ADMINISTRATIVE EXCLUSION & TENANT ISOLATION

### 1. Mandatory Administrative Exclusion Policy
In accordance with HirrApp enterprise architecture standards and the official Recommendation Roadmap:
* **Excluded Administrative Roles**: `ADMIN`, `SUPER_ADMIN`.
* **Security Rationale**: Administrative accounts oversee platform configuration, compliance, and user safety. They must never participate in candidate-job matching algorithms, personalized job recommendations, or user-facing behavioral tracking.
* **Enforcement Point**: `RecommendationSecurityValidator.assertUserNotAdmin(UserPrincipal principal)`
* **Behavior on Violation**: Immediate HTTP 403 `AccessDeniedException` logged with `WARN` audit severity:
  ```text
  Security violation: Administrative user #1 attempted to access recommendation feeds
  ```

---

### 2. Role-Based Category Permissions
Access to recommendation categories is partitioned based on the user's authenticated role and organization privileges:

| Recommendation Category | Authorized Roles | Rejection Behavior |
|---|---|---|
| `CANDIDATES` | `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | 403 AccessDeniedException |
| `HIRING_ACTIONS` | `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER` | 403 AccessDeniedException |
| `JOBS` | All verified job seekers (`USER`), company staff (non-admin) | 403 for `ADMIN` / `SUPER_ADMIN` |
| `SIMILAR_JOBS` | All verified users | 403 for `ADMIN` / `SUPER_ADMIN` |
| `COMPANIES` | All verified users | 403 for `ADMIN` / `SUPER_ADMIN` |
| `PEOPLE` | All verified users | 403 for `ADMIN` / `SUPER_ADMIN` |
| `SKILLS` | All verified job seekers (`USER`) | 403 for `ADMIN` / `SUPER_ADMIN` |
| `CAREER_GROWTH` | All verified job seekers (`USER`) | 403 for `ADMIN` / `SUPER_ADMIN` |
| `INTERVIEW_PREPARATION`| All verified users | 403 for `ADMIN` / `SUPER_ADMIN` |

---

### 3. Multi-Tenant Organization Isolation
Company-specific recommendation configuration is isolated to prevent cross-tenant leakage:
1. **Never Trust Client-Side Parameters**: The user identity and permissions are extracted strictly from the verified Spring Security context (`@AuthenticationPrincipal UserPrincipal`).
2. **Membership Verification**:
   ```java
   Optional<CompanyMember> membership = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId());
   ```
   Requires:
   - `membership.isPresent()`
   - `membership.getStatus() == CompanyMemberStatus.ACTIVE`
   - `membership.getRole() == CompanyRole.COMPANY_OWNER || membership.getRole() == CompanyRole.COMPANY_ADMIN`
3. **Super Admin Platform Oversight**: `SUPER_ADMIN` holds platform governance authority to view and update any tenant configuration when diagnosing operational issues.
4. **Ordinary Users Blocked**: Standard `USER` or company members with operational roles (`INTERVIEWER`, `RECRUITER`) receive an immediate `AccessDeniedException` if attempting to modify organization-wide recommendation settings.
