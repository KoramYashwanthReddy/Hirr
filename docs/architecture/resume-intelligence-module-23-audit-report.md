# HirrApp — Module 23: Resume Duplicate Detection & Candidate Record Reconciliation
## Phase Zero: Existing-System Audit Report

---

### 1. Existing Candidate Identity Model
- **User Entity** (`com.hyrrapp.modules.auth.entity.User`):
  - Primary candidate account entity stored in table `users`.
  - Identity anchors: `id`, `email` (unique index `idx_users_email`), `phone` (VARCHAR(30)), `firstName`, `lastName`, `role` (`Role.USER`, `Role.RECRUITER`, `Role.ADMIN`, `Role.SUPER_ADMIN`), `active` (boolean), `deleted` (boolean, default false), `deletedAt` (LocalDateTime).
  - Candidates are represented by `User` records with `role = Role.USER`.
- **User Profile Entity** (`com.hyrrapp.modules.user.entity.UserProfile`):
  - 1-to-1 extension of `User` in table `user_profiles` (`user_id` unique foreign key).
  - Holds biographical details: `phone`, `headline`, `city`, `state`, `country`, `aboutSummary`, `currentPosition`, `publicVisibility`.
- **Associated Recruitment Entities**:
  - `UserDocument` (`user_documents`): User's uploaded resumes and attachments.
  - `JobApplication` (`job_applications`): User's applications to jobs with status, stage, company reference.
  - `UserSkill` (`user_skills`), `UserExperience` (`user_experiences`), `UserEducation` (`user_educations`): Structured candidate profile records.
  - `Interview` (`interviews`): Scheduled and historical candidate interviews.
- **Identity Integrity Rules**:
  - Email uniqueness is strictly enforced at database and application level.
  - Phone numbers are optional and currently not constrained by unique indexes (enabling phone normalization and candidate deduplication).
  - A user account can own multiple resume documents (`UserDocument`) across time.

---

### 2. Existing Resume Versioning Behavior
- **Module 04 Versioning Architecture** (`com.hyrrapp.modules.resumeintelligence.versioning`):
  - Managed by `ResumeVersionService` and backed by entity `ResumeVersion` (`resume_versions`).
  - Hierarchical structure: `rootDocumentId` tracks the original uploaded document, with sequential `versionNumber` (1, 2, 3...) and `current` flag.
  - Checksum tracking: `fileChecksum` (SHA-256 hex string) is computed on file upload and stored on both `UserDocument` and `ResumeVersion`.
  - Provenance tracking: `ProvenanceType` tracks whether a version was created via direct candidate upload, recruiter update, or system generation.
- **Module 21 Version Comparison** (`com.hyrrapp.modules.resumeintelligence.comparison`):
  - Compares historical versions of resumes for the same candidate across text, skills, experiences, and diagnostics.
  - Computes cryptographic delta between versions based on `fileChecksum`.

---

### 3. Existing Duplicate Detection (Baseline Inventory)
- **Candidate Resume Ingestion Checksum**:
  - `CandidateResumeServiceImpl.uploadResume`: When `isDuplicateDetectionEnabled()` is true, checks `userDocumentRepository.findByUserIdAndCategoryAndFileChecksumAndActiveTrue(userId, "RESUME", checksum)`.
  - Current limitation: Only detects when the *same* user re-uploads an identical document. Does *not* detect across different user accounts, does not perform near-duplicate or normalized text matching, and does not provide an administrative reconciliation workflow.
- **Company & Job Duplicate Detection**:
  - Modules exist for company deduplication (`modules.company`) and bulk job posting deduplication (`modules.jobs.bulk`).
  - No generalized candidate record reconciliation or cross-account resume deduplication exists.

---

### 4. Available Identity and Resume Evidence
1. **Cryptographic File Fingerprint**: SHA-256 hash computed on binary file bytes during ingestion (`UserDocument.fileChecksum`, `ResumeVersion.fileChecksum`).
2. **Normalized Resume Text**: Extracted and normalized text stored in `ResumeExtractionResultEntity.normalizedText` (Module 05).
3. **Structured Contact Evidence**:
   - `ResumeContactExtractionEntity` (Module 06) contains `primaryEmail`, `additionalEmails`, `primaryPhone`, `additionalPhones`, `fullName`.
   - `User` & `UserProfile` contain `email`, `phone`, `firstName`, `lastName`.
4. **Structured Profile Overlap**:
   - Canonical skill overlap via Module 10 (`user_skills`, `CanonicalSkillMatchDto`).
   - Employment history overlap via Module 11 (`user_experiences`, `ExtractedExperienceRecordDto`).
   - Education history overlap via Module 08 (`user_educations`).

---

### 5. Existing Reconciliation Capabilities
- **Current State**: No candidate reconciliation or account merging capabilities currently exist in the repository.
- **Destructive Deletion Risk**: Deleting candidate records (`users`) would break referential integrity across `job_applications`, `interviews`, `user_documents`, and audit tables.
- **Required Architecture for Safe Reconciliation**:
  - Safe canonical merging pattern: Reconcile source candidate into canonical target candidate.
  - Maintain historical reference without deleting rows (mark source candidate as `mergedIntoUserId = targetId`, status = `MERGED_RECONCILED`, `active = false`).
  - Reassign or link existing documents, applications, and interviews with full transactional integrity.
  - Deduplicate profile skills, experiences, and educations without dropping unique historical data.
  - Immutable audit trail: Record every reconciliation action in `CandidateReconciliationAuditEntity`.

---

### 6. Applicable Authorization Rules
- **Candidate Ingestion Flow**:
  - Self-service: A candidate can only see duplicate warnings regarding their own uploads; they must *never* be told the email, name, or account existence of an unrelated candidate if an identical or similar resume is uploaded.
- **Recruiter Role**:
  - Recruiters can view duplicate cases only for candidates who have applied to jobs at the recruiter's company, respecting tenant boundaries via `RecommendationSecurityValidator`.
- **Administrative Roles (`ADMIN`, `SUPER_ADMIN`)**:
  - Authorized to access the global duplicate review queue, inspect side-by-side candidate comparisons, execute review actions, and trigger safe candidate record reconciliation.

---

### 7. Required Backend Changes
1. **Domain & Enums**:
   - `DuplicateCategory`: `EXACT_DOCUMENT`, `NORMALIZED_CONTENT`, `POTENTIAL_CANDIDATE`, `RELATED_RESUME_VERSION`.
   - `DuplicateConfidenceLevel`: `EXACT_MATCH`, `STRONG_DUPLICATE`, `POSSIBLE_DUPLICATE`, `UNCERTAIN_REVIEW_REQUIRED`, `INSUFFICIENT_EVIDENCE`.
   - `DuplicateReviewStatus`: `PENDING_REVIEW`, `CONFIRMED_DUPLICATE`, `RESOLVED_NOT_DUPLICATE`, `DEFERRED`, `RECONCILED`.
   - `ReconciliationStatus`: `NOT_RECONCILED`, `RECONCILIATION_PENDING`, `RECONCILED_SUCCESS`, `RECONCILIATION_FAILED`.
2. **Entities & Repositories**:
   - `DuplicateDetectionCaseEntity` (`duplicate_detection_cases`): Stores detected duplicate relationships, evidence, category, review status, and reconciliation state.
   - `CandidateReconciliationAuditEntity` (`candidate_reconciliation_audits`): Stores audit history of reconciliation decisions.
   - `DuplicateDetectionCaseRepository` & `CandidateReconciliationAuditRepository`.
3. **Services**:
   - `ResumeFingerprintService`: Computes SHA-256 binary hash and normalized text hash/simhash.
   - `ResumeDuplicateDetectionService`: Performs multi-tier duplicate evaluation (exact document, normalized text, contact identity, career history).
   - `CandidateRecordReconciliationService`: Validates pre-reconciliation state, handles conflict resolution, transactionally reassigns applications, interviews, documents, and records audit trail.
4. **Controllers & Endpoints**:
   - `ResumeDuplicateDetectionController`:
     - `POST /api/v1/candidates/me/resumes/duplicate-check`: Candidate pre-upload check (returns safe non-enumerating duplicate status).
     - `GET /api/v1/admin/duplicate-cases`: Admin/recruiter review queue (paginated with search & filters).
     - `GET /api/v1/admin/duplicate-cases/{id}`: Detailed case inspection with comparison payload.
     - `POST /api/v1/admin/duplicate-cases/{id}/review`: Review action (`CONFIRM_DUPLICATE`, `MARK_NOT_DUPLICATE`, `DEFER_REVIEW`, `LINK_RESUME_VERSION`).
     - `POST /api/v1/admin/duplicate-cases/{id}/reconcile`: Execute safe candidate reconciliation.
     - `GET /api/v1/admin/duplicate-cases/{id}/audit`: Audit history.

---

### 8. Required Frontend Changes
1. **Administrative & Recruiter Duplicate Reconciliation Portal**:
   - `frontend/app/admin/duplicate-reconciliation/duplicate-reconciliation.html`
   - `frontend/app/admin/duplicate-reconciliation/duplicate-reconciliation.css`
   - `frontend/app/admin/duplicate-reconciliation/duplicate-reconciliation.js`
   - `frontend/app/admin/duplicate-reconciliation/duplicate-reconciliation.api.js`
   - Features:
     - Real-time KPI summary (Pending Cases, Confirmed Duplicates, Reconciled Candidates, False Positives).
     - Filterable review queue table with status badges and category indicators.
     - Side-by-side Candidate Comparison modal (Profile, Contact, Resumes, Experience, Skills, Applications).
     - Review action buttons (`Confirm Duplicate`, `Not a Duplicate`, `Defer`, `Link as Version`).
     - Safe Reconciliation Modal with explicit impact warnings, conflict preview, and confirmation checkbox.
     - Case Audit History viewer.
2. **Candidate UI Integration**:
   - In `resume-intelligence.html` / `resume-intelligence.js`: When an upload is detected as an exact duplicate or updated version, display appropriate privacy-safe guidance without account enumeration.

---

### 9. Database Changes
- Migration script: `src/main/resources/db/manual/V162_1__resume_duplicate_detection_and_candidate_reconciliation.sql`
- Tables created:
  - `duplicate_detection_cases`
  - `candidate_reconciliation_audits`
- Indexes added for performance:
  - `idx_dup_cases_source_cand`, `idx_dup_cases_target_cand`
  - `idx_dup_cases_source_doc`, `idx_dup_cases_target_doc`
  - `idx_dup_cases_checksum`, `idx_dup_cases_status_cat`

---

### 10. Existing Test Commands
- Backend test:
  `.\mvnw.cmd test -Dtest=ResumeDuplicateDetectionServiceTest,CandidateRecordReconciliationServiceTest`
- Multi-module regression:
  `.\mvnw.cmd test "-Dtest=ResumeJobAlignmentServiceTest,ResumeVersionComparisonServiceTest,RecruiterCandidateSearchModule20Test,ExplainableMatchScoringServiceTest,CandidateResumeIntelligenceServiceTest"`
- Frontend test:
  `node --test frontend/tests/duplicate-reconciliation.test.mjs`

