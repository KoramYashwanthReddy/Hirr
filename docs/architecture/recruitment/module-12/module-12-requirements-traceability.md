# HirrApp Recruitment Architecture — Module 12
## Requirements & Acceptance Traceability Matrix

### 1. Requirements Traceability Overview
This matrix maps the governance requirements, business rules (`REC-001`, `REC-004`, `REC-008`), and candidate profile workstreams to the tangible implementation files, database entities, API endpoints, and verification tests delivered in Module 12.

---

### 2. Traceability Matrix

| Requirement / Rule ID | Workstream | Description | Implementation Artifact | API / Route | Verification Test | Status |
|---|---|---|---|---|---|---|
| **REQ-CAND-001** | Workstream A | Canonical Candidate Identity Resolution | `CandidateProfileServiceImpl.resolveUser`, `User.java` | `/api/v1/candidates/me/profile` | `CandidateIdentityProfileAndRecruitmentRecordTest#testGetMyProfile_CanonicalIdentity` | **VERIFIED** |
| **REQ-CAND-002** | Workstream A | Inactive/Suspended Account Rejection | `CandidateProfileServiceImpl.resolveUser` | All `/api/v1/candidates/me/*` | `CandidateIdentityProfileAndRecruitmentRecordTest#testSuspendedCandidate_Rejected` | **VERIFIED** |
| **REQ-CAND-003** | Workstream B | Idempotent Profile Initialization | `CandidateProfileServiceImpl.initializeMyProfile` | `POST /api/v1/candidates/me/profile/initialize` | `CandidateIdentityProfileAndRecruitmentRecordTest#testInitializeMyProfile_Idempotent` | **VERIFIED** |
| **REQ-CAND-004** | Workstream B | Safe Partial Updates & Validation | `CandidateProfileServiceImpl.updateMyProfile` | `PUT /api/v1/candidates/me/profile` | `CandidateIdentityProfileAndRecruitmentRecordTest#testUpdateMyProfile_NegativeExperience_Rejected` | **VERIFIED** |
| **REQ-CAND-005** | Workstream C | Employment History Date Range Integrity | `CandidateProfileServiceImpl.addEmployment`, `validateEmploymentDates` | `POST /api/v1/candidates/me/employment` | `CandidateIdentityProfileAndRecruitmentRecordTest#testAddEmployment_InvalidDateRange_Rejected` | **VERIFIED** |
| **REQ-CAND-006** | Workstream C | Cross-Candidate Employment Ownership Protection | `CandidateProfileServiceImpl.deleteEmployment` | `DELETE /api/v1/candidates/me/employment/{id}` | `CandidateIdentityProfileAndRecruitmentRecordTest#testDeleteEmployment_CrossCandidateForbidden` | **VERIFIED** |
| **REQ-CAND-007** | Workstream D | Case-Insensitive Skill Duplicate Prevention | `CandidateProfileServiceImpl.addSkill` | `POST /api/v1/candidates/me/skills` | `CandidateIdentityProfileAndRecruitmentRecordTest#testAddSkill_Duplicate_Rejected` | **VERIFIED** |
| **REQ-CAND-008** | Workstream E | Profile Completeness Calculation | `ProfileCompletionServiceImpl`, `getMyCompleteness` | `GET /api/v1/candidates/me/completeness` | `CandidateProfileAndResumeManagementIntegrationTest#testCompletenessCalculation` | **VERIFIED** |
| **REC-004** | Workstream F | Candidate Privacy & Visibility Modes | `UserProfilePrivacy`, `enforceProfileVisibility` | `PUT /api/v1/candidates/me/visibility`, `GET /{id}/profile` | `CandidateIdentityProfileAndRecruitmentRecordTest#testPrivateProfile_CrossCandidate_Forbidden` | **VERIFIED** |
| **REC-008** | Workstream G | Milestone Transparency vs Internal Confidentiality | `CandidateProfileServiceImpl.getMyApplications`, `mapToCandidateApplicationSummary` | `GET /api/v1/candidates/me/applications` | `CandidateIdentityProfileAndRecruitmentRecordTest#testGetMyApplications_SanitizedMilestones` | **VERIFIED** |
| **REC-008** | Workstream G | Internal Draft Offer Redaction from Candidate | `CandidateProfileServiceImpl.mapToCandidateApplicationSummary` | `GET /api/v1/candidates/me/applications` | `CandidateIdentityProfileAndRecruitmentRecordTest#testGetMyApplications_DraftOffer_HiddenFromCandidate` | **VERIFIED** |
| **SEC-IDOR-001** | Workstream G | Application Ownership Enforcement | `CandidateProfileServiceImpl.getMyApplicationById` | `GET /api/v1/candidates/me/applications/{id}` | `CandidateIdentityProfileAndRecruitmentRecordTest#testGetMyApplicationById_CrossCandidate_Forbidden` | **VERIFIED** |

---

### 3. Acceptance Criteria Checklist
- [x] Authenticated candidate resolves canonical `User` identity without duplicate entities.
- [x] Inactive or suspended accounts are rejected with HTTP 401 Unauthorized.
- [x] Profile initialization is idempotent and creates default preferences safely.
- [x] Experience and education validate date sequences and prevent impossible ranges.
- [x] Cross-candidate ownership checks prevent editing or deleting another candidate's records.
- [x] Duplicate skills are prevented.
- [x] Private profiles are protected server-side with HTTP 403 Forbidden.
- [x] Candidate recruitment record endpoints provide milestone transparency without leaking confidential reviewer scores, internal notes, or draft offers (REC-008).
- [x] 100% test pass rate across new and regression suites (52 tests passed).
- [x] Zero port 5432 disruptions; zero destructive DDL operations.

