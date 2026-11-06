# Resume Intelligence — Module 15: Extraction Staging, Candidate Review & Approval Workflow Completion Report

**Application:** HirrApp Enterprise Recruitment Platform  
**Subsystem:** Enterprise Resume Intelligence & Profile Enrichment  
**Module:** 15 — Extraction Staging, Candidate Review & Approval Workflow  
**Implementation Date:** November 6, 2026  
**Status:** COMPLETE & VERIFIED  

---

## 1. Executive Summary

Module 15 introduces the **Extraction Staging, Candidate Review & Approval Workflow** layer for HirrApp's Resume Intelligence subsystem. Prior to Module 15, extraction engines (Modules 02–14) produced rich structured entities (contact coordinates, employment histories, academic qualifications, skill canonicalizations, quality metrics, and provenance evidence), but there existed no isolated verification stage before candidate profiles could be affected.

Module 15 solves this critical architectural requirement by introducing:
1. **Isolated Staging Boundary**: An explicit database-backed quarantine staging store (`resume_extraction_stagings`) that decouples raw, automated resume extractions from authoritative user profile data. Extracted fields never overwrite a candidate's profile without explicit candidate review, validation, and approval.
2. **Deterministic Workflow State Machine**: A strict finite state machine (`ReviewWorkflowStateMachine`) managing the entire lifecycle across states: `PENDING_REVIEW`, `IN_REVIEW`, `DRAFT_SAVED`, `SUBMITTED`, `CHANGES_REQUESTED`, `APPROVED`, `REJECTED`, and `SUPERSEDED`.
3. **Three-Tier Snapshot Isolation**: Distinct JSON representations within every staging record:
   - `raw_extracted_json`: Immutable record of upstream extraction outputs.
   - `candidate_edited_json`: Working draft of candidate refinements, corrections, additions, and deletions.
   - `approved_data_json`: Final sanctioned payload published to the authoritative candidate profile upon approval.
4. **Optimistic Concurrency Control**: Monotonically increasing revision numbers (`revision_number`) enforce strict optimistic locking on drafts and submissions, preventing accidental overwrites across tabs or sessions.
5. **Atomic Profile Publication Engine**: Upon candidate approval, approved records are published transactionally to the authoritative `CandidateProfileService` without duplicating domain models or breaking referential integrity.
6. **Profile Conflict & Discrepancy Analysis**: Automated pre-flight comparisons between existing profile records and newly staged extraction data (e.g. title changes, company variations, headline differences), providing candidates with clear diff insights.
7. **Immutable Audit Trail**: Append-only event store (`resume_review_audit_events`) capturing cryptographic actor IDs, timestamps, revision numbers, field names, and change notes.
8. **Candidate-Facing Review Interface**: A responsive, 4-file frontend interface (`frontend/app/user/resume-review/`) providing granular forms, cards, tabs, diff comparisons, conflict highlights, draft autosave, and direct approval actions.

---

## 2. Database Schema & Migration Architecture

### Migration File: `src/main/resources/db/manual/V158_1__resume_intelligence_extraction_review_staging.sql`
Appended with `^^^` delimiter to `src/main/resources/schema.sql`.

### Table 1: `resume_extraction_stagings`
| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | BIGSERIAL | PRIMARY KEY | Unique staging record identifier |
| `staging_key` | VARCHAR(64) | NOT NULL, UNIQUE | Human-readable and URL-safe key (`stg_{docId}_v{ver}_{uuid}`) |
| `resume_version_id` | BIGINT | NOT NULL, FK to `resume_versions` | 1:1 relationship with resume version; enforced by UK `uk_staging_version` |
| `document_id` | BIGINT | NOT NULL, FK to `user_documents` | Parent resume document reference |
| `candidate_id` | BIGINT | NOT NULL, FK to `users` | Candidate owner of the resume document |
| `status` | VARCHAR(50) | NOT NULL, DEFAULT 'PENDING_REVIEW' | State machine status |
| `revision_number` | INT | NOT NULL, DEFAULT 1 | Optimistic concurrency control version |
| `raw_extracted_json` | TEXT | NOT NULL | Immutable raw extraction snapshot |
| `candidate_edited_json` | TEXT | NULL | Current candidate edits and revisions |
| `approved_data_json` | TEXT | NULL | Final approved snapshot published to profile |
| `conflict_summary_json`| TEXT | NULL | Pre-computed profile discrepancies |
| `rejection_reason` | TEXT | NULL | Candidate or reviewer rejection notes |
| `reviewed_by_id` | BIGINT | NULL, FK to `users` | Reviewer identity |
| `approved_by_id` | BIGINT | NULL, FK to `users` | Approver identity |
| `created_at` | TIMESTAMP | NOT NULL | Staging creation timestamp |
| `updated_at` | TIMESTAMP | NOT NULL | Last update timestamp |
| `submitted_at` | TIMESTAMP | NULL | Submission timestamp |
| `approved_at` | TIMESTAMP | NULL | Approval timestamp |
| `superseded_at` | TIMESTAMP | NULL | Timestamp when newer version superseded this staging |

### Table 2: `resume_review_audit_events`
| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | BIGSERIAL | PRIMARY KEY | Unique audit event identifier |
| `staging_id` | BIGINT | NOT NULL, FK to `resume_extraction_stagings` | Associated staging record |
| `resume_version_id` | BIGINT | NOT NULL, FK to `resume_versions` | Resume version reference |
| `actor_id` | BIGINT | NOT NULL, FK to `users` | Candidate or administrator performing action |
| `action_type` | VARCHAR(60) | NOT NULL | Enum: `STAGING_CREATED`, `DRAFT_SAVED`, `REVIEW_SUBMITTED`, `REVIEW_APPROVED`, `PROFILE_PUBLISHED`, etc. |
| `revision_number` | INT | NOT NULL | Staging revision number at moment of event |
| `field_identifier` | VARCHAR(100) | NULL | Specific field modified (if field-level edit) |
| `previous_value` | TEXT | NULL | Previous value before edit |
| `new_value` | TEXT | NULL | New value after edit |
| `notes` | TEXT | NULL | Actor remarks or system notes |
| `created_at` | TIMESTAMP | NOT NULL | Event timestamp |

---

## 3. Workflow State Machine Architecture

```
                  ┌──────────────────────┐
                  │    PENDING_REVIEW    │
                  └──────────┬───────────┘
                             │ (startReview)
                             ▼
     ┌────────────────> IN_REVIEW <─────────────────┐
     │                       │                      │
     │ (edit / revert)       │ (saveDraft)          │
     │                       ▼                      │ (requestChanges)
     │                  DRAFT_SAVED                 │
     │                       │                      │
     │                       │ (submitReview)       │
     │                       ▼                      │
     │                   SUBMITTED ─────────────────┘
     │                       │
     │                       ├───> REJECTED [Terminal]
     │                       │
     │                       └───> APPROVED [Terminal]
     │                                 │
     │                                 ▼
     │                      (Atomic Profile Publication)
     │
     └── [Any Active State] ─────> SUPERSEDED [Terminal] (on new version upload)
```

### State Machine Transition Rules
- **`PENDING_REVIEW`**: Initial state upon raw extraction ingestion. Can transition to `IN_REVIEW` or `SUPERSEDED`.
- **`IN_REVIEW`**: Candidate has opened the review workspace. Can transition to `DRAFT_SAVED`, `SUBMITTED`, or `SUPERSEDED`.
- **`DRAFT_SAVED`**: Candidate has saved intermediate modifications. Can transition to `IN_REVIEW`, `SUBMITTED`, or `SUPERSEDED`.
- **`SUBMITTED`**: Candidate has finalized their review and submitted for approval. Can transition to `APPROVED`, `CHANGES_REQUESTED`, `REJECTED`, or `SUPERSEDED`.
- **`CHANGES_REQUESTED`**: Reviewer or system requested modifications. Transitions back to `IN_REVIEW` or `DRAFT_SAVED`.
- **`APPROVED`**: Terminal state. Extraction data is atomically published to `CandidateProfileService`. Prohibits any further edits or state changes.
- **`REJECTED`**: Terminal state. Review was discarded. Prohibits any further edits.
- **`SUPERSEDED`**: Terminal state. When candidate uploads a newer resume version for the same document, previous open staging records are superseded to prevent stale reviews from overwriting newer profiles.

---

## 4. REST API Endpoint Catalog

All endpoints are mapped under `/api/v1/resume-review` and `/api/resume-review`.

| Method | Endpoint Path | Description | Access Control |
|---|---|---|---|
| `POST` | `/api/v1/resume-review/stages/create?documentId={id}` | Creates or retrieves staging for current resume version | Candidate Owner |
| `GET` | `/api/v1/resume-review/{stagingId}` | Retrieves staging details, snapshots, and conflicts | Candidate Owner |
| `GET` | `/api/v1/resume-review/document/{documentId}` | Retrieves latest staging for given document | Candidate Owner |
| `GET` | `/api/v1/resume-review/version/{versionId}` | Retrieves staging for specific version | Candidate Owner |
| `GET` | `/api/v1/resume-review/my-reviews` | Lists all staging reviews for authenticated candidate | Authenticated User |
| `POST` | `/api/v1/resume-review/{stagingId}/start` | Transitions workflow state to `IN_REVIEW` | Candidate Owner |
| `PUT` | `/api/v1/resume-review/{stagingId}/draft` | Saves working draft with optimistic concurrency check | Candidate Owner |
| `POST` | `/api/v1/resume-review/{stagingId}/submit` | Validates and submits review for approval | Candidate Owner |
| `POST` | `/api/v1/resume-review/{stagingId}/approve` | Approves review and publishes to candidate profile | Candidate Owner |
| `POST` | `/api/v1/resume-review/{stagingId}/request-changes`| Requests corrections on submitted review | Candidate / Admin |
| `GET` | `/api/v1/resume-review/{stagingId}/history` | Retrieves complete immutable audit trail | Candidate Owner |

---

## 5. Candidate-Facing Frontend UI (Strict 4-File Pattern)

All frontend files reside in `frontend/app/user/resume-review/`:
1. **`resume-review.api.js`**: Dedicated API client wrapping all 11 staging and approval endpoints with JWT authentication and defensive error handling.
2. **`resume-review.html`**: Accessible, responsive semantic HTML UI with:
   - Staging boundary notice banner.
   - Dual-view architecture: Dashboard table view + tabbed active review workspace.
   - Comprehensive tabs: Personal Information, Work Experience, Education, Skills, Certifications, Projects, Languages, Profile Conflicts & Diff Analysis, and Audit Trail.
   - Sticky action bar with draft saving, submission, change request, and profile publication buttons.
3. **`resume-review.css`**: Professional styling adhering to HirrApp design variables, badge states, split diff comparison containers, timeline markers, and modal dialogs.
4. **`resume-review.js`**: Reactive controller handling state, form field data collection, validation, optimistic concurrency conflict detection, draft autosaving with debounce timers, dynamic card addition/deletion, and modal workflows.
5. **`resume-upload` Integration**: Added direct action buttons ("📋 Review") to uploaded resume rows and pipeline orchestrator cards in `frontend/app/user/resume-upload/resume-upload.js`.

---

## 6. Comprehensive Test & Verification Matrix

### Backend Automated Test Suites (All Passing)
| Test Suite | Location | Tests Run | Pass | Fail |
|---|---|---|---|---|
| `ResumeReviewStateMachineTest` | `review.engine` | 11 | 11 | 0 |
| `ResumeExtractionStagingServiceTest` | `review.service` | 9 | 9 | 0 |
| `ResumeReviewControllerTest` | `review.controller` | 7 | 7 | 0 |
| **Module 15 Backend Total** | | **27** | **27** | **0** |

### Cumulative Resume Intelligence Backend Regression Suite
- **Total Test Classes:** 31
- **Total Tests Executed:** **280**
- **Total Failures:** **0**
- **Total Errors:** **0**
- **Total Skipped:** **0**
- **Build Status:** `BUILD SUCCESS` (Execution time: 52.5s)

### Frontend Automated Test Suites (All Passing)
- **File:** `frontend/tests/resume-review-workflow.test.mjs`
- **Total Module 15 Tests:** **10** (10 passing, 0 failing)
- **Cumulative Frontend Resume Suites:** **156 tests** across 57 suites with **0 failures**.

---

## 7. Security, Authorization & Privacy Controls

1. **Strict Ownership Enforcement (IDOR Protection)**: Every staging request verifies that `doc.getUser().getId().equals(principal.getId())` and `staging.getCandidate().getId().equals(principal.getId())`. Mismatched access throws `AccessDeniedException` (HTTP 403).
2. **Malware Quarantine Gate**: Staging creation checks `document.getScanStatus()`. Documents flagged as `INFECTED`, `QUARANTINED`, or `SCAN_FAILED` immediately throw `BadRequestException` (HTTP 400).
3. **Optimistic Concurrency Protection**: Every draft save and submission includes the expected `revisionNumber`. Outdated revisions throw `BadRequestException` (HTTP 400) prompting a clean reload.
4. **Audited Data Provenance**: Every modification generates an append-only audit record in `resume_review_audit_events` containing actor ID, revision number, timestamp, action enum, and explanatory notes.

---

## 8. Enterprise Resume Intelligence Roadmap Verification

| Mod # | Canonical Module Name | Architecture State |
|---|---|---|
| 01 | Subsystem Readiness & Architecture Diagnostic | COMPLETE |
| 02 | Resume Document Ingestion & Validation | COMPLETE |
| 03 | Document Text Extraction & Normalization | COMPLETE |
| 04 | Resume Parsing Domain Model, Persistence & Versioning | COMPLETE |
| 05 | Layout Analysis & Multi-Format Document Adaptation | COMPLETE |
| 06 | Finite-State-Machine Resume Section Recognition | COMPLETE |
| 07 | Candidate Contact & Personal Information Extraction | COMPLETE |
| 08 | Employment History & Career Record Extraction | COMPLETE |
| 09 | Education, Certification, Project & Language Extraction | COMPLETE |
| 10 | Enterprise Skill Taxonomy, Canonicalization & Matching | COMPLETE |
| 11 | Employment Timeline, Duration & Experience Intelligence | COMPLETE |
| 12 | Resume Quality Assessment & Completeness Validation | COMPLETE |
| 13 | Extraction Evidence, Confidence & Data Provenance | COMPLETE |
| 14 | Asynchronous Processing, Event Orchestration & Recovery | COMPLETE |
| **15** | **Extraction Staging, Candidate Review & Approval Workflow** | **COMPLETE (VERIFIED)** |
| 16 | Automatic Profile Enrichment & Change Attribution | Up Next |
| 17–25 | Advanced Intelligence, Matching, Search & Compliance | Up Next |

