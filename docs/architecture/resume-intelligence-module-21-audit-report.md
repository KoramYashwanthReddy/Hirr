# Phase Zero Audit Report: Module 21 — Resume Version Comparison & Change Intelligence

**Subsystem:** HirrApp Enterprise Resume Intelligence Subsystem  
**Module Index:** Module 21 of 25 (Canonical Roadmap)  
**Audit Date:** November 6, 2026  
**Auditor:** Principal Software Architect, Spring Boot & Database Engineer  

---

## 1. Existing System Audit & Findings

### 1.1 Resume Versioning Architecture
- **Entity Model**:
  - `ResumeVersion` (`resume_versions` table): Immutable record of each version of a candidate's resume.
    - Primary key: `id` (BIGSERIAL)
    - Identity & Hierarchy: `candidate_id`, `document_id` (FK to `user_documents`), `root_document_id`, `version_number`, `parent_version_id`.
    - Metadata: `file_checksum` (SHA-256), `file_name`, `file_size`, `mime_type`, `storage_reference`, `processing_status`, `provenance_type`.
    - Active Version: `is_current` (boolean, unique per root document via query index `idx_resume_versions_current`).
    - Unique Constraint: `uq_resume_versions_root_version` on `(root_document_id, version_number)`.
  - `UserDocument` (`user_documents` table):
    - Stores file metadata, `parent_document_id` (pointing to root document ID), `version`, `primary`, and `storage_reference`.
- **Version Lifecycle**:
  - Initial upload: creates version 1 (`provenance_type = INITIAL_UPLOAD`, `root_document_id = document.id`).
  - Replacement upload: `ResumeVersionService.replaceResume` checks file checksum. If identical, records audit and retains existing version without creating duplicate. If different, creates next sequential version (`version_number = max + 1`).
  - Legacy backward-compatibility: `getOrCreateVersionForDocument` lazily initializes version 1 if an older document record lacks a `resume_versions` entry.

### 1.2 Structured Extraction Data & Historical Preservation
- **Historical Preservation Status**: **FULLY PRESERVED**. Past version data is **never** overwritten:
  - `resume_extraction_results` stores raw text, normalized text, page count, word count, line count, character count, and OCR status keyed by `resume_version_id`.
  - `resume_parsing_results` stores JSON `structured_payload`, parser version, schema version, and confidence score keyed by `resume_version_id`.
  - Downstream extraction services maintain historical snapshots accessible via:
    - `ResumeContactExtractionService.getContactForVersion(principal, documentId, versionNumber)`
    - `ResumeExperienceExtractionService.getExperienceForVersion(principal, documentId, versionNumber)`
    - `ResumeQualificationsExtractionService.getQualificationsForVersion(principal, documentId, versionNumber)`
    - `ResumeSkillCanonicalizationService.getSkillsForVersion(principal, documentId, versionNumber)`
    - `ResumeQualityAssessmentService.getAssessmentForVersion(principal, documentId, versionNumber)`
- **Candidate Review & Staging Isolation**:
  - `ResumeExtractionStaging` records review drafts (`extractedData`, `editedData`, `approvedData`).
  - Historical extraction snapshots are immutable; candidate reviews and edits do not alter the historical extraction output.

### 1.3 Security & Authorization Constraints
- All candidate endpoints reside under `/api/v1/candidates/me/resume-intelligence`.
- Spring Security enforces authenticated principal (`@PreAuthorize("isAuthenticated()")`).
- Document and version access is authorized by comparing `document.userId == principal.getId()` and `resumeVersion.candidateId == principal.getId()`.
- Cross-candidate version comparison is strictly forbidden: both baseline and comparison versions must belong to the authorized candidate and share the same root document hierarchy (or permitted resumes).

---

## 2. Comparison Engine Design & Specifications

### 2.1 Deterministic Comparison Algorithm
1. **Normalization**:
   - String fields: trimmed, whitespace-collapsed, case-folded where appropriate (e.g., job titles, skill terms).
   - Date fields: parsed to ISO-8601 / `LocalDate` to compare chronological values rather than raw textual date representations.
2. **Collection Matching Strategies**:
   - **Skills**: Match by `canonicalSkillId` (Module 10 taxonomy) or normalized canonical name.
   - **Employments**: Match by `recordId` (if available), or compound key (`normalized employer` + `normalized job title`). If ambiguous, match by overlapping start/end date intervals.
   - **Education**: Match by normalized `degree/qualification` + `institution`.
   - **Certifications**: Match by normalized `certification name` + `issuing authority`.
   - **Projects**: Match by normalized `project name`.
   - **Languages**: Match by normalized `language name`.
3. **Change Categorization**:
   - `ADDED`: Item newly present in the comparison version.
   - `REMOVED`: Item present in baseline but missing from comparison version.
   - `MODIFIED`: Matched item with field-level differences (e.g. title promotion, updated dates, expanded responsibilities).
   - `UNCHANGED`: Matched item with zero detected field-level differences.
   - `EXTRACTION_CHANGED`: Differences arising from parser enhancements or extraction uncertainty (e.g., file checksum is identical, or parser rule detected an unmapped skill without underlying document alteration).
   - `NOT_COMPARABLE`: Disparate schemas or inaccessible evaluation rules.
4. **Quality Assessment Comparison (Module 12 Integration)**:
   - Compares overall quality score (delta points, e.g. +10, -5).
   - Compares completeness score.
   - Compares rule set versions; if incompatible, marks as non-comparable.
   - Tracks resolved issues and newly flagged issues.
5. **Document Diagnostics Comparison**:
   - Filename change, file size delta, word count delta, page count delta.
   - SHA-256 checksum comparison: flags whether underlying file was actually modified.

---

## 3. Implementation Plan

1. **Backend Package**: `com.hyrrapp.modules.resumeintelligence.comparison`
   - DTOs:
     - `ResumeVersionComparisonRequest`: `baselineVersionNumber`, `comparisonVersionNumber`, `documentId`.
     - `ResumeVersionComparisonResultDto`: comprehensive comparison output.
     - Section change DTOs: `FieldChangeDto`, `SkillChangeDto`, `EmploymentChangeDto`, `EducationChangeDto`, `CertificationChangeDto`, `ProjectChangeDto`, `LanguageChangeDto`, `QualityAssessmentComparisonDto`, `DocumentDiagnosticsComparisonDto`, `ComparisonSummaryDto`.
   - Service:
     - `ResumeVersionComparisonService` & `ResumeVersionComparisonServiceImpl`.
   - Controller:
     - `ResumeVersionComparisonController` exposing:
       - `POST /api/v1/candidates/me/resume-intelligence/resumes/{documentId}/compare`
       - `GET /api/v1/candidates/me/resume-intelligence/resumes/{documentId}/compare?baselineVersion={v1}&comparisonVersion={v2}`
       - `GET /api/v1/candidates/me/resume-intelligence/resumes/{documentId}/versions`
2. **Frontend Integration**:
   - `frontend/app/user/resume-intelligence/resume-intelligence.api.js`: Add `getResumeVersions(documentId)` and `compareResumeVersions(documentId, baselineVersion, comparisonVersion)`.
   - `frontend/app/user/resume-intelligence/resume-intelligence.html`:
     - Add "Compare Versions" button in Tab 3 header and detail header.
     - Add Version Comparison view / modal with selectors, chronological direction indicator, summary metrics, side-by-side comparison tables, and change filters.
   - `frontend/app/user/resume-intelligence/resume-intelligence.css`: Add styles for version comparison selectors, side-by-side diff tables, and change category pills (`ADDED`, `REMOVED`, `MODIFIED`, `EXTRACTION_CHANGED`).
   - `frontend/app/user/resume-intelligence/resume-intelligence.js`: Wire up version comparison UI, version selection, API calls, error handling, and change filtering.
3. **Automated Testing**:
   - Backend unit and integration tests in `src/test/java/com/hyrrapp/modules/resumeintelligence/comparison/ResumeVersionComparisonServiceTest.java`.
   - Frontend tests in `frontend/tests/resume-version-comparison.test.mjs`.

