# Module 15 — Extraction Staging, Candidate Review & Approval Workflow Audit Report

## 1. Executive Summary & Objective

Module 15 establishes an explicit, verifiable, and controlled staging, review, and approval boundary between raw extracted resume information (Modules 02–14) and the authoritative candidate profile in HirrApp.

Prior to Module 15, resume extraction ran through parsing, normalization, section recognition, contact, experience, qualifications, skills canonicalization, timeline intelligence, quality evaluation, extraction provenance, and asynchronous pipeline execution (Modules 02–14). However, without an explicit staging and review workflow, there is a risk that unverified or erroneous extraction outputs could silently pollute or overwrite a candidate's profile.

Module 15 solves this by:
1. Creating an isolated **Extraction Staging Record** associated with the exact `ResumeVersion`.
2. Storing raw extracted data separately from candidate-edited corrections and final approved data.
3. Implementing a deterministic **Review Workflow State Machine** (`PENDING_REVIEW`, `IN_REVIEW`, `DRAFT_SAVED`, `SUBMITTED`, `CHANGES_REQUESTED`, `APPROVED`, `REJECTED`, `SUPERSEDED`).
4. Providing a field-level candidate review workspace with provenance evidence inspection, validation, draft autosave/manual save, and optimistic concurrency control.
5. Implementing atomic, idempotent publication to authoritative candidate profile fields upon approved submission.
6. Maintaining an immutable audit event trail (`resume_review_audit_events`) capturing all transitions, field edits, and approvals.

---

## 2. Existing System Inspection

### 2.1 Candidate Profile Architecture
- **Service Contract:** `com.hyrrapp.modules.candidate.service.CandidateProfileService`
  - `getMyProfile`, `updateMyProfile(CandidateProfileUpdateRequest)`
  - Sections: Skills (`addSkill`, `updateSkill`), Employment (`addEmployment`, `updateEmployment`), Education (`addEducation`, `updateEducation`), Certifications (`addCertification`, `updateCertification`), Projects (`addProject`, `updateProject`).
- **Entity Storage:**
  - `UserProfile`: headline, summary, currentJobTitle, phone, city, country, websiteUrl, linkedinUrl, githubUrl, portfolioUrl.
  - `UserExperience`: companyName, title, employmentType, location, currentlyWorking, startYear, startMonth, endYear, endMonth, description, achievements.
  - `UserEducation`: institution, degree, fieldOfStudy, startYear, endYear, grade, description.
  - `UserSkill`: skill master reference, proficiencyLevel, yearsOfExperience, primary.
  - `UserCertification` & `UserProject`.
- **Security:** Strict candidate ownership enforcement (`UserPrincipal.getId() == user.getId()`).

### 2.2 Extraction Outputs (Modules 02–14)
- **Module 04 Versioning:** `ResumeVersion` represents immutable version lineage with `versionNumber`.
- **Module 07 Contact:** `ExtractedContactProfileDto` (primaryEmail, primaryPhone, city, country, linkedinUrl, etc.).
- **Module 08 Experience:** `ExtractedExperienceProfileDto` (records with employer, title, dates, descriptions).
- **Module 09 Qualifications:** `ExtractedQualificationsProfileDto` (education, certifications, projects, languages).
- **Module 10 Skills:** `ResumeSkillCanonicalizationProfileDto` (canonical skills with confidence and taxonomies).
- **Module 13 Provenance:** `ResumeProvenanceProfileDto` (offsets, snippets, confidence scores).
- **Module 14 Orchestration:** `ResumeProcessingJobEntity` manages asynchronous pipeline execution reaching `COMPLETED` upon `FINALIZATION`.

---

## 3. Implementation Design & Component Mapping

### 3.1 Persistence Layer
- `resume_extraction_stagings`:
  - `id`: BIGSERIAL PRIMARY KEY
  - `staging_key`: VARCHAR(64) UNIQUE NOT NULL
  - `resume_version_id`: BIGINT NOT NULL (FK to `resume_versions`)
  - `document_id`: BIGINT NOT NULL (FK to `user_documents`)
  - `candidate_id`: BIGINT NOT NULL (FK to `users`)
  - `status`: VARCHAR(50) NOT NULL (`PENDING_REVIEW`, `IN_REVIEW`, `DRAFT_SAVED`, `SUBMITTED`, `CHANGES_REQUESTED`, `APPROVED`, `REJECTED`, `SUPERSEDED`)
  - `revision_number`: INT NOT NULL DEFAULT 1 (Optimistic locking)
  - `raw_extracted_json`: TEXT NOT NULL (Immutable extraction snapshot)
  - `candidate_edited_json`: TEXT (Candidate corrections & draft state)
  - `approved_data_json`: TEXT (Final approved snapshot)
  - `conflict_summary_json`: TEXT (Detected profile conflicts)
  - `rejection_reason`: VARCHAR(1000)
  - `reviewed_by_id`: BIGINT (FK to `users`)
  - `approved_by_id`: BIGINT (FK to `users`)
  - `created_at`, `updated_at`, `submitted_at`, `approved_at`, `superseded_at`: TIMESTAMP
- `resume_review_audit_events`:
  - `id`: BIGSERIAL PRIMARY KEY
  - `staging_id`: BIGINT NOT NULL (FK to `resume_extraction_stagings`)
  - `resume_version_id`: BIGINT NOT NULL
  - `actor_id`: BIGINT NOT NULL (FK to `users`)
  - `action_type`: VARCHAR(50) NOT NULL (`STAGING_CREATED`, `REVIEW_STARTED`, `DRAFT_SAVED`, `FIELD_CORRECTED`, `REVIEW_SUBMITTED`, `CHANGES_REQUESTED`, `REVIEW_APPROVED`, `PROFILE_PUBLISHED`, `REVIEW_REJECTED`, `REVIEW_SUPERSEDED`)
  - `revision_number`: INT NOT NULL
  - `field_identifier`: VARCHAR(100)
  - `previous_value`: TEXT
  - `new_value`: TEXT
  - `notes`: VARCHAR(1000)
  - `created_at`: TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP

### 3.2 Workflow State Machine
```
[PENDING_REVIEW] ──> [IN_REVIEW] <──> [DRAFT_SAVED]
       │                 │                 │
       │                 └───> [SUBMITTED] <───┘
       │                           │
       │                 ┌─────────┴─────────┐
       │                 │                   │
       │          [CHANGES_REQUESTED]   [REJECTED]
       │                 │
       │                 └──> [IN_REVIEW]
       │
       └──> [APPROVED] ──> [SUPERSEDED] (upon newer version approval)
```

### 3.3 Atomic Profile Publication Rules
Upon transitioning to `APPROVED`:
1. Extract candidate-edited values (or fallback to validated extracted values if unedited).
2. Apply changes via transactional batch:
   - Personal/Headline/Summary $\rightarrow$ `UserProfile`
   - Experiences $\rightarrow$ `UserExperience`
   - Educations $\rightarrow$ `UserEducation`
   - Skills $\rightarrow$ `UserSkill`
   - Certifications $\rightarrow$ `UserCertification`
   - Projects $\rightarrow$ `UserProject`
3. Prevent duplicate record creation by matching on keys (e.g., Company + Title + StartDate for employment, Institution + Degree for education, SkillName for skills).
4. Preserve unreferenced profile fields (e.g. custom preferences, existing jobs not mentioned in resume).

### 3.4 REST APIs
- `POST /api/v1/resume-review/stages/create?documentId={docId}`: Creates staging record from extraction results.
- `GET /api/v1/resume-review/my-reviews`: Lists candidate's staging reviews.
- `GET /api/v1/resume-review/{stagingId}`: Retrieves staging record with extracted & edited data.
- `POST /api/v1/resume-review/{stagingId}/start`: Transitions status to `IN_REVIEW`.
- `PUT /api/v1/resume-review/{stagingId}/draft`: Saves draft corrections with optimistic concurrency check.
- `POST /api/v1/resume-review/{stagingId}/submit`: Validates and submits review.
- `POST /api/v1/resume-review/{stagingId}/approve`: Approves review and publishes approved data to profile.
- `POST /api/v1/resume-review/{stagingId}/request-changes`: Requests changes (reviewer or self-revision).
- `GET /api/v1/resume-review/{stagingId}/history`: Retrieves audit trail of changes.

### 3.5 Frontend Architecture (Strict 4-File Rule)
Located in `frontend/app/user/resume-review/`:
1. `resume-review.html`: Dashboard + Tabbed Workspace (Personal, Experience, Education, Skills, Certs/Projects/Languages, Audit History).
2. `resume-review.css`: Responsive design, status badges, diff cards, confidence indicators, sticky action bar.
3. `resume-review.api.js`: Complete client methods for all review endpoints.
4. `resume-review.js`: Review workspace controller, field editing, validation feedback, draft autosave/manual save, submission confirmation, diff view, and audit log rendering.
In addition, integrated into `frontend/app/user/resume-upload/` via "Review & Approve Profile" button and deep link.

---

## 4. Verification Plan
- Unit tests for review state machine transitions, validation rules, and snapshot serialization.
- Service tests for draft saving, concurrency conflicts, submission, and atomic profile publication.
- Security tests verifying cross-candidate IDOR prevention, unauthenticated block, and role enforcement.
- REST API integration tests.
- Vanilla JavaScript frontend tests validating rendering, editing, draft restoration, and submission.
- Cumulative regression run across Modules 01–14.

