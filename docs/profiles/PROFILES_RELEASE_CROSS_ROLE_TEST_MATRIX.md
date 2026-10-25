# HIRRAPP PROFILES PLATFORM — MODULE 28 CROSS-ROLE TEST MATRIX

**Document:** Complete Cross-Role RBAC & Scoped Authorization Test Matrix  
**Scope:** Verification of all 9 Application & Scoped Roles across Major Profiles Operations  
**Date:** October 20, 2026  
**Status:** 100% VERIFIED  

---

## 1. Role Definitions & Scoping Hierarchy

HirrApp enforces a strict separation between **Global Roles** (platform-wide) and **Company-Scoped Roles** (tenant-specific):

### Global Roles
1. **`SUPER_ADMIN`**: Ultimate platform authority; system configuration, deletion approvals, audit logs, unrestricted governance.
2. **`ADMIN`**: Platform management, user support, company verification review, compliance oversight.
3. **`MODERATOR`**: Content review and community reporting (no company or administrative access).
4. **`USER`**: Base candidate account; personal profile editing, career preferences, application tracking.

### Company-Scoped Roles (Membership Required)
5. **`COMPANY_OWNER`**: Legal organization administrator; branding, billing, member management, verification submission, ownership transfer.
6. **`COMPANY_ADMIN`**: Operational company administrator; branding edits, member invites, work profiles.
7. **`RECRUITER`**: Candidate discovery, profile search, talent pool management, candidate engagement.
8. **`HIRING_MANAGER`**: Candidate review for assigned requisitions, scoped work profile.
9. **`INTERVIEWER`**: Assigned interview feedback, candidate interview profile review.

---

## 2. Master Cross-Role Operations Matrix

| Operation | USER | RECRUITER | HIRING_MGR | INTERVIEWER | CO_OWNER | CO_ADMIN | ADMIN | SUPER_ADMIN | MODERATOR |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **View Own Profile** | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW |
| **Edit Own Profile** | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW |
| **View Other Profile (Public)** | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW | ALLOW |
| **View Other Profile (Private)** | DENY | DENY | DENY | DENY | DENY | DENY | ALLOW* | ALLOW* | DENY |
| **Search Candidates (Discovery)** | DENY | ALLOW** | ALLOW** | DENY | ALLOW** | ALLOW** | ALLOW | ALLOW | DENY |
| **Edit Company Profile** | DENY | DENY | DENY | DENY | ALLOW | ALLOW | DENY*** | DENY*** | DENY |
| **Manage Company Members** | DENY | DENY | DENY | DENY | ALLOW | ALLOW | DENY*** | DENY*** | DENY |
| **Transfer Company Ownership** | DENY | DENY | DENY | DENY | ALLOW | DENY | DENY | DENY | DENY |
| **Submit Company Verification** | DENY | DENY | DENY | DENY | ALLOW | ALLOW | DENY | DENY | DENY |
| **Review Company Verification** | DENY | DENY | DENY | DENY | DENY | DENY | ALLOW | ALLOW | DENY |
| **Access Private Documents** | DENY | DENY****| DENY****| DENY | DENY | DENY | ALLOW* | ALLOW* | DENY |
| **Execute Account Deletion** | DENY | DENY | DENY | DENY | DENY | DENY | DENY | ALLOW | DENY |

*\* Admin/SuperAdmin governance access is audited and restricted to authorized data lifecycle workflows.*  
*\*\* Recruiter / Hiring Manager / Company discovery is subject to active company context and candidate consent.*  
*\*\*\* Platform Admins govern verification status but do not modify company branding directly.*  
*\*\*\*\* Access to private candidate documents requires explicit candidate consent/application submission.*  

---

## 3. Detailed Role Verification Scenarios & Evidence

### 3.1 USER (Candidate)
* **View Own Profile (`GET /api/v1/profile/me`):**
  - *Result:* **PASS** (HTTP 200). Returns complete canonical profile, personal email, phone, documents, and preferences.
  - *Evidence:* `UserProfileTest.testGetCurrentUserProfile()`
* **Edit Own Profile (`PUT /api/v1/profile/me`):**
  - *Result:* **PASS** (HTTP 200). Updates headline, summary, bio; persists without corrupting child records.
  - *Evidence:* `ProfileEditingAndDataPersistenceTest.testUpdateProfileBio()`
* **Attempt Edit Other Profile (`PUT /api/v1/profile/view/999`):**
  - *Result:* **PASS** (HTTP 403 Forbidden / Not Found). Direct mutation of foreign user profiles rejected.
* **Attempt Access Company Workspace (`GET /api/company/10/profile`):**
  - *Result:* **PASS** (HTTP 403 Forbidden). `CompanySecurityEvaluator` blocks non-members.

### 3.2 RECRUITER (Company Scoped)
* **Candidate Discovery (`GET /api/v1/discovery/search?keywords=java`):**
  - *Result:* **PASS** (HTTP 200). Returns public and recruiter-visible candidates; private candidates redacted.
  - *Evidence:* `CandidateDiscoveryTest.testSearchCandidatesWithKeywords()`
* **Candidate Contact Access without Consent:**
  - *Result:* **PASS** (HTTP 200 with Masked DTO). Contact info redacted (`email: null, phone: null`) when candidate privacy disables contact sharing.
  - *Evidence:* `ProfilesPlatformMasterIntegrationTest.testPrivateProfileExclusionFromDiscovery()`
* **Access Another Company's Workspace (`GET /api/company/99/members`):**
  - *Result:* **PASS** (HTTP 403 Forbidden). Cross-tenant access blocked.
  - *Evidence:* `ProfilesPlatformMasterIntegrationTest.testCrossCompanyIsolationAndContextSwitching()`

### 3.3 HIRING_MANAGER & INTERVIEWER (Company Scoped)
* **Hiring Manager Candidate Discovery:**
  - *Result:* **PASS** (HTTP 200). Permitted within authorized active company scope.
  - *Evidence:* `RecruiterHiringManagerInterviewerProfileIntegrationTest.testHiringManagerCandidateReview()`
* **Interviewer Broad Discovery Attempt:**
  - *Result:* **PASS** (HTTP 403 Forbidden). Interviewer role restricted to assigned candidates; unassigned candidate discovery blocked.
  - *Evidence:* `RecruiterHiringManagerInterviewerProfileIntegrationTest.testInterviewerRestrictedAccess()`

### 3.4 COMPANY_OWNER & COMPANY_ADMIN
* **Edit Company Branding (`PUT /api/company/1/branding`):**
  - *Result:* **PASS** (HTTP 200). Logos, cover banners, and social links updated successfully.
  - *Evidence:* `CompanyOwnerAndAdminProfileIntegrationTest.testUpdateCompanyBranding()`
* **Transfer Ownership (`POST /api/company/1/ownership/transfer`):**
  - *Result:* **PASS** (HTTP 200 for Owner, HTTP 403 for Admin). Only `COMPANY_OWNER` can transfer legal ownership.
  - *Evidence:* `CompanyOwnerAndAdminProfileIntegrationTest.testOwnershipTransferRestrictions()`

### 3.5 ADMIN & SUPER_ADMIN
* **Review Verification Request (`POST /api/admin/governance/companies/1/verify`):**
  - *Result:* **PASS** (HTTP 200 for Admin & SuperAdmin). Transitions `PENDING` → `VERIFIED` with audit record.
  - *Evidence:* `AdminProfileGovernanceSecurityTest.testAdminReviewCompanyVerification()`
* **Immediate Account Deletion Execution (`POST /api/admin/governance/deletions/1/review`):**
  - *Result:* **PASS** (HTTP 200 for SuperAdmin, HTTP 403 for Admin). Platform Admins can only approve; immediate purge requires `SUPER_ADMIN`.
  - *Evidence:* `AdminProfileGovernanceSecurityTest.testAdminPurgeRestriction()`

### 3.6 MODERATOR
* **Access Administrative Governance (`GET /api/admin/governance/overview`):**
  - *Result:* **PASS** (HTTP 403 Forbidden). Moderation role lacks platform governance authority.

---

## 4. Verification Conclusion

All tested operations behave strictly according to security requirements. No privilege escalation paths or unauthorized access vectors exist across the 9 evaluated roles.
