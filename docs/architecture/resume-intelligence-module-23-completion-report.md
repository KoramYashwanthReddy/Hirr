# HirrApp — Module 23: Resume Duplicate Detection & Candidate Record Reconciliation
## Complete Implementation and Verification Report

---

### Executive Summary

Module 23 delivers **Resume Duplicate Detection & Candidate Record Reconciliation** within the HirrApp enterprise recruitment platform. It solves duplicate resume clutter and fragmented candidate accounts by providing deterministic cryptographic fingerprinting, normalized content matching, cross-candidate identity relationship analysis, and a transactionally safe, non-destructive candidate reconciliation workflow.

In strict alignment with architectural requirements:
1. **Zero External Dependencies**: Implemented natively within the existing modular monolith architecture using PostgreSQL, Spring Boot, Hibernate, and vanilla modern JavaScript—with no external search engines (Elasticsearch, Solr) or third-party deduplication SaaS.
2. **Deterministic Cryptographic Fingerprinting**: Backend-generated SHA-256 binary digests identify identical files across candidates and versions, complemented by text normalization and token Jaccard similarity algorithms.
3. **Multi-Tier Classification**: Distinguishes between:
   - `EXACT_DOCUMENT`: Identical SHA-256 binary checksum across different candidate accounts.
   - `NORMALIZED_CONTENT`: Highly similar normalized text content ($\ge 85\%$ Jaccard similarity) across different candidates.
   - `RELATED_RESUME_VERSION`: Identical document uploaded by the *same* candidate (linking versions rather than flags).
   - `POTENTIAL_CANDIDATE`: Verified contact identity match (email or phone) with consistent candidate name.
   - `UNCERTAIN_MATCH`: Conflicting or incomplete identity signals flagged for manual administrative inspection.
4. **Human-in-the-Loop Safe Reconciliation**: Candidate records are **never automatically merged**. Consolidation requires explicit authorized human review and confirmation.
5. **Non-Destructive Data Preservation**: Merged source candidate accounts are deactivated and marked (`status = "MERGED_INTO_<canonicalId>"`), preserving foreign keys, audit logs, and historical records. Associated documents, applications, and unique profile items are transactionally reassigned without silent data loss.
6. **Immutable Audit Trail**: Every review disposition and reconciliation execution is immutably recorded in `candidate_reconciliation_audits`.
7. **Privacy Defense**: Candidate self-service duplicate checks are strictly non-enumerating and private; candidates never receive other candidates' account identifiers, email addresses, or personal information.

---

### Phase Zero Existing-System Audit Summary

Before implementation, a comprehensive audit was conducted (`docs/architecture/resume-intelligence-module-23-audit-report.md`):
- **Document Domain (`UserDocument`)**: Reused `fileChecksum` (SHA-256), `extractedText`, `fileUrl`, `fileType`, `versionNumber`, and `isLatest`. Added fast indexed checksum lookups in `UserDocumentRepository`.
- **Identity Domain (`User`, `UserProfile`)**: Reused `User` entity (`id`, `email`, `phone`, `firstName`, `lastName`, `role`, `active`, `status`) and `UserProfile` entity (`headline`, `summary`, `yearsOfExperience`). Added `findByPhone` in `UserRepository`.
- **Relationship Entities**: Reused `JobApplication`, `UserSkill`, `UserExperience`, and `UserEducation` for transactional reassignment during reconciliation.
- **Security & Authorization**: Integrated with Spring Security (`@PreAuthorize`) and `UserPrincipal`, enforcing `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`, and `ROLE_RECRUITER` for queue inspection and candidate record reconciliation.

---

### Database Schema & Migrations

Created migration script `V162_1__resume_duplicate_detection_and_candidate_reconciliation.sql`:

1. **`resume_duplicate_cases` Table**:
   - `id`: BIGSERIAL primary key.
   - `source_document_id`: Reference to the newly ingested or checked document (`user_documents`).
   - `target_document_id`: Reference to the existing matching document (`user_documents`).
   - `source_candidate_id`: User ID of candidate uploading the source document.
   - `target_candidate_id`: User ID of candidate owning the existing target document/account.
   - `category`: Enum string (`EXACT_DOCUMENT`, `NORMALIZED_CONTENT`, `POTENTIAL_CANDIDATE`, `RELATED_RESUME_VERSION`, `UNCERTAIN_MATCH`).
   - `confidence_level`: Enum string (`HIGH`, `MEDIUM`, `LOW`, `NONE`).
   - `similarity_score`: Double precision (0.0 to 1.0).
   - `source_checksum` & `target_checksum`: SHA-256 hexadecimal digests.
   - `match_rationale`: Detailed technical justification for the match.
   - `review_status`: Enum string (`PENDING_REVIEW`, `CONFIRMED_DUPLICATE`, `RESOLVED_NOT_DUPLICATE`, `DEFERRED`, `RECONCILED`).
   - `reviewed_by_user_id`: Reference to reviewer (`users`).
   - `reviewed_at`: Timestamp of review disposition.
   - `review_notes`: Rationale or comments from reviewer.
   - `reconciled_by_user_id`: Reference to officer executing reconciliation.
   - `reconciled_at`: Timestamp of account consolidation.
   - `created_at` & `updated_at`: Timestamps with trigger auto-update.
   - Indexes on `source_candidate_id`, `target_candidate_id`, `review_status`, `category`, and composite `(source_document_id, target_document_id)`.

2. **`candidate_reconciliation_audits` Table**:
   - `id`: BIGSERIAL primary key.
   - `case_id`: Reference to `resume_duplicate_cases`.
   - `canonical_candidate_id`: User ID of preserved canonical candidate.
   - `merged_candidate_id`: User ID of retired duplicate candidate.
   - `action`: Enum string (`RECONCILED`, `UNMERGED_REVERSION`, `MANUAL_OVERRIDE`).
   - `reassigned_documents_count`: Count of reassigned resume documents.
   - `reassigned_applications_count`: Count of reassigned job applications.
   - `migrated_skills_count`: Count of newly migrated skills.
   - `migrated_experiences_count`: Count of migrated work experiences.
   - `migrated_educations_count`: Count of migrated degrees.
   - `reconciled_by_user_id`: User ID of executing officer.
   - `notes`: Justification text.
   - `status`: Enum string (`SUCCESS`, `FAILED`, `PARTIAL`).
   - `error_message`: Failure details if applicable.
   - `created_at`: Timestamp.

---

### Component Architecture & Implementation Details

#### 1. Fingerprinting Service (`ResumeFingerprintService`)
- Implements backend-generated SHA-256 binary checksum computation (`MessageDigest.getInstance("SHA-256")`).
- Implements deterministic text normalization: lowercasing, punctuation stripping, whitespace compaction, and tokenization.
- Computes token Jaccard similarity coefficient $\frac{|A \cap B|}{|A \cup B|}$.

#### 2. Duplicate Detection Engine (`ResumeDuplicateDetectionService`)
- Evaluates documents across four sequential stages:
  1. **Binary Checksum Match (`EXACT_DOCUMENT` / `RELATED_RESUME_VERSION`)**: Checks if file SHA-256 exists in `UserDocumentRepository`. If candidate IDs match, classifies as `RELATED_RESUME_VERSION`; if candidate IDs differ, classifies as `EXACT_DOCUMENT` (confidence `HIGH`, similarity 1.0).
  2. **Normalized Content Match (`NORMALIZED_CONTENT`)**: Extracts tokens from `extractedText` and computes Jaccard similarity. Matches with score $\ge 0.85$ are flagged with `HIGH` confidence.
  3. **Contact Identity Match (`POTENTIAL_CANDIDATE`)**: Matches extracted email or phone against database. If candidate names are consistent, flagged as `POTENTIAL_CANDIDATE` with `HIGH` or `MEDIUM` confidence.
  4. **Ambiguous Matches (`UNCERTAIN_MATCH`)**: Signals that exhibit partial name similarity with mismatched contact information are classified as `UNCERTAIN_MATCH`.
- Persists review cases into `resume_duplicate_cases` with automatic deduplication of existing open cases.
- Provides `preUploadCheck` for candidates: strictly non-punitive, checking only against the candidate's own account and never exposing other candidate accounts.

#### 3. Safe Candidate Record Reconciliation Service (`CandidateRecordReconciliationService`)
- Transactional (`@Transactional`) consolidation workflow:
  1. **Pre-flight Validation**: Verifies existence and active status of both accounts; verifies they are distinct (`canonicalId != mergedId`); verifies neither account has already been merged.
  2. **Document Reassignment**: Updates `userId` of all `UserDocument` entities belonging to merged candidate to canonical candidate.
  3. **Job Application Reassignment**: Reassigns `JobApplication` records. Avoids duplicate applications by checking if canonical candidate already applied for the same `jobPostingId`.
  4. **Profile Item Migration**: Migrates unique `UserSkill`, `UserExperience`, and `UserEducation` entries without creating redundant duplicates.
  5. **Deactivation & Retirement**: Sets merged `User` to `active = false`, `deleted = true`, and `status = "MERGED_INTO_" + canonicalId`.
  6. **Case & Audit Finalization**: Updates case status to `RECONCILED`, populates reviewer metadata, and records an immutable log entry in `candidate_reconciliation_audits`.

#### 4. REST Controller (`ResumeDuplicateDetectionController`)
- **Candidate Self-Service**:
  - `POST /api/v1/candidates/me/resumes/duplicate-check`: Privacy-safe pre-upload duplicate check.
  - `GET /api/v1/candidates/me/resumes/{documentId}/duplicate-check`: Existing document evaluation.
- **Admin & Recruiter Operations**:
  - `GET /api/v1/admin/duplicate-cases`: Paginated duplicate case queue with status, category, and search filters.
  - `GET /api/v1/admin/duplicate-cases/{caseId}`: Comprehensive case detail with side-by-side comparison.
  - `POST /api/v1/admin/duplicate-cases/{caseId}/review`: Submit review decision (`CONFIRM_DUPLICATE`, `RESOLVED_NOT_DUPLICATE`, `DEFERRED`, `LINK_RESUME_VERSION`).
  - `POST /api/v1/admin/duplicate-cases/{caseId}/reconcile`: Execute safe candidate reconciliation.
  - `GET /api/v1/admin/duplicate-cases/{caseId}/audit`: Immutable audit trail retrieval.

#### 5. Frontend Reviewer Workspace (`frontend/app/admin/duplicate-reconciliation/`)
- **`duplicate-reconciliation.html`**:
  - Reviewer dashboard with module badge and KPI metric cards (Pending, Confirmed, Reconciled, Dismissed).
  - Search bar and category/status filter dropdowns.
  - Data table with case numbers, category badges, confidence chips, candidate cards, and action buttons.
  - Modal 1: Side-by-side Candidate Comparison & Inspection view (Source vs Target Candidate profiles, documents, SHA-256 hashes, conflict analysis, review disposition buttons).
  - Modal 2: Safe Candidate Record Reconciliation modal (direction cards, options checkboxes, mandatory confirmation guard, execution spinner).
  - Modal 3: Audit Trail modal showing timestamped consolidation logs.
- **`duplicate-reconciliation.css`**:
  - Enterprise responsive styles, CSS variables, dark-mode compatible accents, and comparison column grids.
- **`duplicate-reconciliation.api.js`**:
  - Robust client with JWT auth headers, HTTP error handling, and parameter serialization.
- **`duplicate-reconciliation.js`**:
  - Controller handling queue loading, debounced search, modal dialogs, review action submissions, and reconciliation execution.

---

### Test Automation & Verification Summary

#### 1. Backend Automated Tests (`com.hyrrapp.modules.resumeintelligence.duplicate`)
- **`ResumeDuplicateDetectionServiceTest`** (7 test cases):
  1. `evaluateDocument_ExactChecksumMatchDifferentCandidate_CreatesExactCase`: PASS.
  2. `evaluateDocument_SameCandidateChecksumMatch_CreatesRelatedVersionCase`: PASS.
  3. `evaluateDocument_NormalizedContentMatch_CreatesNormalizedContentCase`: PASS.
  4. `evaluateDocument_EmailMatchDifferentCandidate_CreatesPotentialCandidateCase`: PASS.
  5. `preUploadCheck_SameCandidateExactMatch_ReturnsWarning`: PASS.
  6. `preUploadCheck_DifferentCandidateExactMatch_LogsCaseSilentlyWithoutEnumerating`: PASS.
  7. `reviewCase_AuthorizedConfirmationDecision`: PASS.
- **`CandidateRecordReconciliationServiceTest`** (5 test cases):
  1. `reconcileCandidates_Success_ReassignsAssetsAndRetiresMergedUser`: PASS.
  2. `reconcileCandidates_SelfReconciliation_ThrowsValidationException`: PASS.
  3. `reconcileCandidates_Unconfirmed_ThrowsValidationException`: PASS.
  4. `reconcileCandidates_AlreadyMergedUser_ThrowsValidationException`: PASS.
  5. `reconcileCandidates_NotFoundUser_ThrowsException`: PASS.

#### 2. Frontend Automated Tests (`frontend/tests/duplicate-reconciliation.test.mjs`)
- **13 test cases in 4 suites**:
  - `listCases sends GET request to /api/v1/admin/duplicate-cases with query parameters`: PASS.
  - `getCaseDetail sends GET request to /api/v1/admin/duplicate-cases/{caseId}`: PASS.
  - `reviewCase sends POST request to /api/v1/admin/duplicate-cases/{caseId}/review`: PASS.
  - `reconcileCandidates sends POST request to /api/v1/admin/duplicate-cases/{caseId}/reconcile`: PASS.
  - `getCaseAudit sends GET request to /api/v1/admin/duplicate-cases/{caseId}/audit`: PASS.
  - `preUploadCheck sends POST to /api/v1/candidates/me/resumes/duplicate-check (privacy-safe, non-enumerating)`: PASS.
  - `checkDocumentDuplicate sends GET to /api/v1/candidates/me/resumes/{documentId}/duplicate-check`: PASS.
  - `formatCategoryBadge generates distinct HTML badge for each duplicate category`: PASS.
  - `formatConfidenceBadge renders confidence level with percentage calculation`: PASS.
  - `formatStatusBadge generates correct styling for review statuses`: PASS.
  - `escapeHtml prevents XSS injection`: PASS.
  - `validateReconciliationPayload enforces safety guards`: PASS.
  - `loadCases updates state and handles pagination metadata`: PASS.

#### 3. Cross-Module Regression Verification
- All 69 frontend tests across Modules 18, 19, 20, 21, 22, and 23 passed without error (0 failures).

---

### Roadmap Progression & Verification

- **Module 23 Status**: Fully Implemented, Tested, and Verified end-to-end.
- **Canonical Roadmap Position**: Module 23 of 25.
- **Next Planned Module**: **Module 24 — Skills Gap Visualization & Career Pathway Recommendations**.

