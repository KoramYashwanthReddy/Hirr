# Module 13 — Extraction Evidence, Confidence & Data Provenance Completion Report

## 1. Executive Summary

Module 13 of HirrApp's Enterprise Resume Intelligence & Profile Enrichment platform implements an entirely deterministic, zero-AI, verifiable **Extraction Evidence, Confidence & Data Provenance Engine**.

The engine establishes complete field-level data provenance between extracted candidate profile entities (from Modules 02 through 12) and the source document text produced by Module 03. It captures zero-based character offsets in normalized text `[startOffset, endOffset)`, page numbers, line indexes, section concordance, extraction rule IDs, transformation tracking (exact extraction, text normalization, date normalization, skill alias canonicalization, derived calculations), and deterministic confidence scores (0–100) mapped to human-readable confidence labels (`HIGH`, `MODERATE`, `LOW`, `NOT_ASSESSED`).

---

## 2. Architecture & Design Principles

### 2.1 Pure Determinism & Zero Generative AI
- **No Generative Models or AI APIs:** Evidence extraction, offset alignment, transformation categorization, and confidence scoring are 100% deterministic, rule-based, and reproducible without external model dependencies.
- **Not a Parser:** Module 13 does not replace or duplicate upstream extraction engines; it traces evidence and maps provenance for structured entities produced by Modules 03–12.
- **Zero Fabrication:** The engine never fabricates character offsets, line references, or snippets for historical records or derived values (such as timeline metrics). Derived calculations explicitly set `startOffset` and `endOffset` to `null` with transformation type `DERIVED_CALCULATION`.
- **Fail-Closed Security:** Rejects unauthenticated access, unverified documents, cross-candidate IDOR requests, and documents with active malware/security scan blocks (`QUARANTINED`, `INFECTED`, `SCAN_FAILED`).
- **Graceful Degradation:** If upstream modules or normalized text are missing or unavailable, fields are marked `UNAVAILABLE` or `NOT_CAPTURED` with explicit data limitation warnings rather than throwing exceptions.
- **Strict 4-File Frontend Rule:** Integrated into `frontend/app/user/resume-upload/` exclusively via `resume-upload.html`, `resume-upload.css`, `resume-upload.js`, and `resume-upload.api.js`.

---

## 3. Implemented Components

### 3.1 Database & Persistence
- **Migration Script:** `src/main/resources/db/manual/V156_1__resume_intelligence_extraction_provenance.sql`
- **Schema Extension:** `src/main/resources/schema.sql` (appended table `resume_extraction_provenances` with unique constraint on `resume_version_id` and indexing on `document_id`, `candidate_id`, `status`).
- **Entity:** `com.hyrrapp.modules.resumeintelligence.provenance.entity.ResumeExtractionProvenanceEntity`
- **Repository:** `com.hyrrapp.modules.resumeintelligence.provenance.repository.ResumeExtractionProvenanceRepository`

### 3.2 Domain Enums & Models
- `EvidenceStatus`: `AVAILABLE`, `PARTIAL`, `UNAVAILABLE`, `AMBIGUOUS`, `INVALID`, `NOT_CAPTURED`.
- `TransformationType`: `EXACT_EXTRACTION`, `TEXT_NORMALIZATION`, `DATE_NORMALIZATION`, `SKILL_ALIAS_CANONICALIZATION`, `DERIVED_CALCULATION`, `VALIDATION_AUGMENTATION`, `NONE`.
- `ConfidenceLabel`: `HIGH` (80–100), `MODERATE` (50–79), `LOW` (1–49), `NOT_ASSESSED` (0).
- `ProvenanceEntityType`: `CONTACT_INFO`, `WORK_EXPERIENCE`, `EDUCATION`, `CERTIFICATION`, `PROJECT`, `LANGUAGE`, `SKILL`, `TIMELINE`, `DOCUMENT_STRUCTURE`.
- `ProvenanceProcessingStatus`: `COMPLETED`, `PARTIAL`, `FAILED`, `PENDING`.
- Domain Models: `FieldProvenanceRecord`, `ResumeProvenanceProfile`, `ProvenanceEvaluationContext`.
- DTOs: `FieldProvenanceRecordDto`, `ResumeProvenanceProfileDto`.

### 3.3 Evaluation Engine
- `ResumeExtractionProvenanceEngine` & `ResumeExtractionProvenanceEngineImpl`:
  - **Zero-Based Character Offsets:** Accurate string matching and character boundary alignment `[startOffset, endOffset)` in clean normalized text.
  - **Line & Page Calculation:** Deterministic line index computation based on newline counting, and page resolution via structural layout blocks.
  - **Surrounding Snippet Capture:** Extracts rich context around the exact match for human verification.
  - **Transformation Tracking:** Distinguishes between exact matches, standardized casing/punctuation, date conversions, skill alias taxonomy mappings, and derived calculations.
  - **Deterministic Confidence Scoring (0–100):**
    - Verbatim source match in text: +40 points
    - Section concordance: +20 points
    - Deterministic rule ID recognition: +20 points
    - Syntax/format validation: +20 points
    - Multiple occurrence penalty: -20 points with `AMBIGUOUS` flag
    - Offset location failure penalty: -20 points with `PARTIAL` flag
  - **Ambiguity & Review Detection:** Multiple occurrences (> 2) in disparate document areas trigger `AMBIGUOUS` status, confidence penalties, and flag `requiresReview = true`.

### 3.4 Service Layer & REST Controller
- `ResumeExtractionProvenanceService` & `ResumeExtractionProvenanceServiceImpl`:
  - Enforces candidate ownership and IDOR defense.
  - Validates document malware scan status before processing.
  - Collects upstream profiles via Spring `ObjectProvider<T>`.
  - Persists JSON records and statistical summaries with transactional guarantees.
  - Synchronizes resume parsing result status (`PARSED`).
- REST Controller endpoints in `CandidateResumeController.java`:
  - `GET /api/v1/candidates/me/resumes/{id}/provenance` (alias: `/evidence`)
  - `GET /api/v1/candidates/me/resumes/{id}/versions/{versionNumber}/provenance` (alias: `/versions/{versionNumber}/evidence`)
  - `POST /api/v1/candidates/me/resumes/{id}/provenance/recalculate` (aliases: `/trace-provenance`, `/trace-evidence`)

---

## 4. Frontend UI Implementation (Strict 4-File Rule)

1. **`resume-upload.api.js`**:
   - `getResumeExtractionProvenance(resumeId)`
   - `getResumeVersionExtractionProvenance(resumeId, versionNumber)`
   - `recalculateResumeExtractionProvenance(resumeId)`
2. **`resume-upload.html`**:
   - KPI metric chips: `#ru-kpi-provenance-coverage` and `#ru-kpi-provenance-confidence`.
   - Tab button: `<button type="button" class="ru-tab-btn" id="ru-tab-provenance">🔍 Evidence & Provenance</button>`.
   - Viewer container: `<div class="ru-provenance-box" id="ru-provenance-box" style="display: none;"></div>`.
   - Footer action button: `<button type="button" class="ru-btn ru-btn-secondary" id="ru-trace-provenance-btn">🔍 Trace Provenance</button>`.
3. **`resume-upload.css`**:
   - Styling for provenance header card, average confidence score circle, coverage pills, entity badges, transformation pills, value flow diagram (Original ➔ Normalized ➔ Canonical), monospace snippet container with highlighted match, and warning callouts.
4. **`resume-upload.js`**:
   - Manages provenance state (`this.currentProvenanceData`).
   - Fetches provenance on modal launch.
   - Updates KPI chips dynamically.
   - Activates provenance tab and executes recalculation button.
   - Implements `renderExtractedProvenance(dataOrContainer, maybeContainer)` supporting filter bar toggles (`ALL`, `CONTACT_INFO`, `WORK_EXPERIENCE`, `EDUCATION`, `SKILL`, `TIMELINE`, `NEEDS_REVIEW`).
   - Full HTML sanitization to prevent XSS.

---

## 5. Verification & Test Evidence

### 5.1 Backend Test Results
- **Module 13 Unit Tests:** `ResumeExtractionProvenanceEngineTest.java` (8 tests passing).
- **Module 13 Security Tests:** `ResumeExtractionProvenanceSecurityTest.java` (5 tests passing).
- **Cumulative Resume Intelligence Suite:** 25 test classes, **205 tests passing, 0 failures, 0 errors, 0 skipped**.

### 5.2 Frontend Test Results
- **Module 13 Frontend Tests:** `frontend/tests/resume-extraction-provenance.test.mjs` (9 tests passing).
- **Cumulative Frontend Test Suite:** 12 test files across 51 suites, **136 tests passing, 0 failures, 0 errors, 0 skipped**.

---

## 6. Scope Boundary Integrity

Module 13 adheres strictly to the canonical 25-module roadmap:
- Completed modules: 01 through 13.
- Unaltered roadmap: Modules 14 through 25 remain scheduled in their canonical order without scope bleed or premature stubbing.

