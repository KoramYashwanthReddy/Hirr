# Module 21 — Resume Version Comparison & Change Intelligence: Implementation & Verification Report

**HirrApp Resume Intelligence System**  
**Engineering Delivery Standards: Production Grade**  
**Author:** Principal Software Architect & Engineering Team  
**Date:** March 2026  
**Status:** COMPLETE & VERIFIED  

---

## 1. Executive Summary

Module 21 introduces **Resume Version Comparison & Change Intelligence** to HirrApp's Resume Intelligence pipeline. This capability empowers candidates to inspect structured, deterministic differences between successive (or arbitrary) versions of their uploaded resumes.

Rather than relying on nondeterministic LLM-based diffing or unstructured plain-text string comparison, Module 21 leverages HirrApp's existing extraction snapshots across domain tables and canonical skill ontologies to compute exact, explainable, and categorized diffs across:
- **Canonical Skills Taxonomy** (Module 10) with category classification and confidence scoring.
- **Career Employment History & Tenure** (Module 11) with compound matching (company + job title), date normalization, and tenure delta calculation.
- **Academic Education & Qualifications** (Module 11) with degree and institution matching.
- **Certifications, Projects, and Languages** (Module 11).
- **Quality & Completeness Assessment** (Module 12) with overall score delta, grade delta, completeness score delta, and quality issue diffs.
- **Cryptographic & File Diagnostics** (SHA-256 checksum comparison, file size delta, line/word/page count deltas).
- **Separation of Document vs. Extraction Differences** (`EXTRACTION_CHANGED`): If underlying document binaries match by SHA-256 hash but extracted entities differ, the engine categorizes changes as `EXTRACTION_CHANGED` rather than misleading candidate-authored edits.

The entire feature has been delivered end-to-end, verified by **7 backend unit tests** and **11 frontend automated unit tests** (45 tests across all regression suites), with zero compiler errors and zero regressions.

---

## 2. Existing-System Audit & Reuse Strategy

As verified in Phase Zero (`docs/architecture/resume-intelligence-module-21-audit-report.md`), HirrApp already maintains a robust resume versioning and extraction snapshot persistence architecture:
1. **Resume Version Entity (`ResumeVersion`)**: Maintains `versionNumber`, `documentId`, `rootDocumentId`, `uploadedAt`, and `status`.
2. **Snapshot Persistence**:
   - `resume_extraction_results` stores extraction payload snapshots per version (`version_number`).
   - `resume_parsing_results` stores raw parsed document text and metadata per version.
   - Individual domain services (`ResumeContactExtractionService`, `ResumeExperienceExtractionService`, `ResumeQualificationsExtractionService`, `ResumeSkillCanonicalizationService`, `ResumeQualityAssessmentService`) implement `get...ForVersion(principal, rootDocId, versionNumber)` and fallback gracefully to `get...ForDocument(principal, documentId)`.
3. **No Duplicate Parsers**: Module 21 strictly reuses existing parsed representations and extracted snapshots. It does not spawn background workers or re-parse documents when running comparisons.

---

## 3. Comparison Engine Architecture & Data Model

### 3.1 Change Categories (`ChangeCategory.java`)
Every comparison item is assigned a deterministic category:
- `ADDED`: Present in comparison version, absent in baseline version.
- `REMOVED`: Present in baseline version, absent in comparison version.
- `MODIFIED`: Present in both versions with differing attributes (e.g., job dates, description, skill confidence).
- `UNCHANGED`: Identical in both versions.
- `EXTRACTION_CHANGED`: Extracted data differs despite identical binary checksums (SHA-256), indicating extraction heuristics/model updates rather than candidate document modification.
- `NOT_COMPARABLE`: Missing snapshot data preventing deterministic comparison.

### 3.2 Comparison Domain DTOs
All comparison models reside in package `com.hyrrapp.modules.resumeintelligence.comparison.dto`:
- `ResumeVersionComparisonRequest`: Input containing `documentId`, `baselineVersionNumber`, and `comparisonVersionNumber`.
- `ResumeVersionComparisonResultDto`: Top-level response containing metadata, direction, summary, diagnostics, quality diffs, and item lists.
- `ComparisonSummaryDto`: Aggregated metrics (`totalChanges`, `addedCount`, `modifiedCount`, `removedCount`, `extractionDifferenceCount`, `qualityScoreDelta`, `summaryHeadline`, `changeHighlights`).
- `DocumentDiagnosticsComparisonDto`: Cryptographic checksum match, file size delta, page count delta, word count delta.
- `SkillChangeDto`: Canonical skill ID, name, category, baseline/comparison confidence, delta.
- `EmploymentChangeDto`: Company, job title, tenure months delta, changed fields, baseline/comparison snapshots.
- `EducationChangeDto`: Institution, degree, graduation year, grade.
- `CertificationChangeDto`: Name, issuing organization, issue year.
- `ProjectChangeDto`: Name, role, description.
- `LanguageChangeDto`: Language, proficiency level.
- `QualityAssessmentComparisonDto`: Baseline and comparison scores, grade delta, issues added/resolved.
- `FieldChangeDto`: Scalar field diffs (e.g. candidate name, email, phone, location).

---

## 4. Deterministic Comparison Algorithms

### 4.1 Canonical Skills Comparison
- Skills are indexed by `canonicalSkillId` (or normalized canonical name if unlinked).
- If present in comparison but not baseline: `ADDED`.
- If present in baseline but not comparison: `REMOVED`.
- If present in both:
  - If confidence delta exceeds 0.05: `MODIFIED`.
  - Otherwise: `UNCHANGED`.
- If binary SHA-256 checksums match but skills differ: assigned `EXTRACTION_CHANGED`.

### 4.2 Employment Experience Comparison
- Matched via compound key: `normalized(companyName) + "::" + normalized(jobTitle)`.
- If unmatched by compound key, fallback fuzzy match by company name with job title modification.
- Computes `tenureDeltaMonths = comparisonMonths - baselineMonths`.
- Identifies specific `changedFields` (e.g., `["START_DATE", "DESCRIPTION", "IS_CURRENT"]`).

### 4.3 Document Diagnostics & Content Identity
- Compares SHA-256 hashes:
  - If `baselineChecksum.equalsIgnoreCase(comparisonChecksum)`: `checksumMatches = true`.
  - Any entity divergence is flagged with an explicit warning: *"Underlying document files are cryptographically identical; entity differences reflect extraction updates."*
- Computes deltas: `fileSizeDelta`, `wordCountDelta`, `lineCountDelta`, `pageCountDelta`.

### 4.4 Quality Assessment Delta
- Computes `scoreDelta = comparisonOverallScore - baselineOverallScore`.
- Tracks resolved quality issues (`issuesResolved`) and new quality issues introduced (`newIssues`).

---

## 5. REST API Endpoints

Module 21 exposes candidate-secured REST endpoints in `ResumeVersionComparisonController`:

| Method | Path | Description | Security |
|--------|------|-------------|----------|
| `GET` | `/api/v1/candidates/me/resume-intelligence/resumes/{documentId}/versions` | List all historical versions for document | `CANDIDATE` / `USER` owner |
| `POST` | `/api/v1/candidates/me/resume-intelligence/resumes/{documentId}/compare` | Compare baseline vs comparison versions (JSON body) | `CANDIDATE` / `USER` owner |
| `GET` | `/api/v1/candidates/me/resume-intelligence/resumes/{documentId}/compare?baseline=1&comparison=2` | Compare baseline vs comparison versions (query parameters) | `CANDIDATE` / `USER` owner |

### Request Payload Example:
```json
{
  "documentId": 101,
  "baselineVersionNumber": 1,
  "comparisonVersionNumber": 2
}
```

### Response Payload Structure:
```json
{
  "documentId": 101,
  "rootDocumentId": 101,
  "baselineVersion": { "versionNumber": 1, "filename": "v1.pdf" },
  "comparisonVersion": { "versionNumber": 2, "filename": "v2.pdf" },
  "comparisonDirection": "v1 -> v2 (Chronological)",
  "summary": {
    "totalChanges": 3,
    "addedCount": 2,
    "modifiedCount": 1,
    "removedCount": 0,
    "qualityScoreDelta": 6,
    "summaryHeadline": "Resume Comparison: v1 -> v2 (Chronological)",
    "changeHighlights": [
      "+2 skills added: Docker, Kubernetes",
      "Tenure expanded by 14 months"
    ]
  },
  "diagnosticsComparison": {
    "checksumMatches": false,
    "fileSizeDelta": 24000,
    "wordCountDelta": 85
  },
  "skillChanges": [
    { "canonicalSkillName": "Docker", "changeCategory": "ADDED" }
  ],
  "employmentChanges": [
    { "companyName": "Acme Corp", "changeCategory": "MODIFIED", "tenureDeltaMonths": 14 }
  ]
}
```

---

## 6. Candidate-Facing UI / UX Implementation

The frontend is integrated into `frontend/app/user/resume-intelligence/`:
- **`resume-intelligence.html`**:
  - Located under Tab 3 (*"Versions & Provenance"*).
  - Version Pickers with smart auto-defaults (`compare-baseline-select`, `compare-comparison-select`).
  - Direction badge (`v1 -> v2 (Chronological)` vs `v2 -> v1 (Reverse Inspection)`).
  - Quick swap button (`btn-swap-versions` ⇄).
  - KPI Summary card with total changes, added, modified, removed, and extraction difference metrics.
  - Interactive Filter Tabs: `ALL`, `ADDED`, `MODIFIED`, `REMOVED`, `EXTRACTION_CHANGED`.
  - Cryptographic checksum diagnostics container.
  - Side-by-side diff grids for Skills, Employment, Education, Certifications, Projects, Languages, and Personal Info.
- **`resume-intelligence.css`**:
  - Modern styling matching HirrApp design language.
  - Category tag colors: `.added` (green), `.modified` (blue/amber), `.removed` (red), `.extraction_changed` (purple).
  - Responsive layout for desktop, tablet, and mobile.
- **`resume-intelligence.api.js`**:
  - `getResumeVersions(documentId)`
  - `compareResumeVersions(documentId, baselineVersion, comparisonVersion)`
- **`resume-intelligence.js`**:
  - State management (`comparisonData`, `comparisonFilter`, `availableVersions`).
  - Automatic version select population and direction badge updating.
  - Full DOM rendering and dynamic client-side filtering.

---

## 7. Security, Privacy & Data Protection

1. **Candidate Isolation**: Verified through `UserPrincipal`. Candidates can only view and compare versions belonging to their own account. Cross-candidate access attempts are denied with `403 Forbidden` / `ResourceNotFoundException`.
2. **Contact Info Masking**: Contact and personal details in comparison diffs are strictly bound to the authenticated owner's session.
3. **Immutability of Audit Trails**: Comparisons operate purely as read-only computations over persisted extraction and document snapshots; no historical data is modified or overwritten during comparison.

---

## 8. Automated Testing & Verification Evidence

### 8.1 Backend Unit Tests
File: `ResumeVersionComparisonServiceTest.java` (7 test cases):
- `compareVersions_ChronologicalAddedSkills`: Verifies skill additions and chronological direction labeling.
- `compareVersions_IdenticalBinaryDocuments`: Verifies SHA-256 match, flagging differences as `EXTRACTION_CHANGED`.
- `compareVersions_ReverseInspection`: Verifies direction labeling when baseline > comparison version.
- `compareVersions_CareerHistoryDifferences`: Verifies employment tenure delta and compound key matching.
- `compareVersions_QualityAssessmentScoreDelta`: Verifies quality score diffing (+8 pts) and issue delta.
- `compareVersions_InvalidVersionNumber`: Verifies exception handling when invalid version numbers are requested.
- `compareVersions_CrossCandidateAccessForbidden`: Verifies candidate authorization isolation.

**Result:** `Tests run: 7, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`).

### 8.2 Frontend Unit Tests
File: `frontend/tests/resume-version-comparison.test.mjs` (11 test cases):
- `getResumeVersions` sends GET request with valid headers.
- `compareResumeVersions` sends POST request with correct payload serialization.
- `compareResumeVersions` handles HTTP errors cleanly.
- Direction calculation (Chronological, Reverse, Self).
- Category filtering (`ALL`, `ADDED`, `MODIFIED`, `REMOVED`, `EXTRACTION_CHANGED`).
- Binary SHA-256 checksum identity detection.
- File size and word count formatting.
- Quality score delta badge calculation (+/-).
- Controller state management and HTML escaping.

**Result:** `11/11 tests pass` (`duration_ms: 27.8ms`).

### 8.3 Regression Suite
Ran all frontend suites (`resume-version-comparison`, `resume-intelligence-candidate`, `recruiter-candidate-search`, `match-explanation`):
- **45 tests across 16 suites: 45 passed, 0 failed.**

---

## 9. Architectural Boundaries & Next Module Alignment

- **Scope Adherence:** Module 21 is implemented completely and in isolation.
- **Strict Boundary:** Module 22 (*Recruiter Search Alert & Candidate Match Notification*) has **not** been started, preserving the exact 25-module canonical roadmap.
- **Production Standard:** No mocks in production paths, no dummy stubs, and clean separation of concerns throughout the modular monolith.

