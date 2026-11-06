# Module 13 — Extraction Evidence, Confidence & Data Provenance Initial Audit Report

## 1. Executive Summary

This audit evaluates the existing repository infrastructure of HirrApp's Enterprise Resume Intelligence & Profile Enrichment platform for implementing **Module 13 — Extraction Evidence, Confidence & Data Provenance**.

Module 13 establishes deterministic, verifiable traceability between parsed candidate profile fields and the source document text produced across Modules 03 through 12. It provides exact character-offset tracking, source snippet validation, transformation logging (e.g. raw abbreviations to canonical taxonomy skills), and rule-based confidence assessments without generative AI or external LLM APIs.

---

## 2. Existing Provenance Capabilities & Upstream Integration Points

| Module | Upstream Artifact / Entity | Existing Provenance & Metadata Captured | Gaps / Required Enhancements for Module 13 |
| :--- | :--- | :--- | :--- |
| **Module 03: Text Extraction** | `ExtractionResult`, `PageExtractionData` | Multi-page text boundaries, line counts, character counts, OCR flags. | Offset mapping from normalized text to page number. |
| **Module 05: Layout Adaptation** | `LayoutAdaptationResultDto`, `StructuralBlockDto` | Page number, block type, start line, end line, text content. | Connecting structural block boundaries with field text spans. |
| **Module 06: Section Recognition** | `SectionRecognitionResultDto`, `RecognizedSectionDto` | Section types, start/end lines, original and normalized headings, match types, confidence reasons. | Linking individual field extractions to the recognized section container. |
| **Module 07: Contact Extraction** | `ExtractedContactProfileDto`, `ExtractedContactField` | Field types, raw values, normalized values, line indexes, rule IDs, ambiguity flags. | Capturing zero-based start/end character offsets in normalized text. |
| **Module 08: Experience Extraction** | `ExtractedExperienceProfileDto`, `ExtractedExperienceRecordDto` | Company names, job titles, start/end dates, raw date ranges, source sections, start/end lines, completeness flags. | Generating snippet spans and offsets for individual fields (company, title, dates, responsibilities). |
| **Module 09: Qualifications** | `ExtractedQualificationsProfileDto`, records | Degrees, institutions, certifications, project names, languages, source sections, line numbers, warnings. | Tracing character offsets and original vs. normalized credentials. |
| **Module 10: Skills Taxonomy** | `ResumeSkillCanonicalizationProfileDto`, `CanonicalSkillMatchDto` | Original term, canonical name, category, match method (`EXACT`, `ALIAS`, `NORMALIZED`), confidence score, source section, source line. | Tracing exact snippet context around matched terms. |
| **Module 11: Timeline Duration** | `ResumeEmploymentTimelineProfileDto`, records | Derived durations, calendar intervals, overlaps, gaps. | Labeling as `TransformationType.DERIVED_CALCULATION` rather than verbatim resume text. |
| **Module 12: Quality Assessment** | `ResumeQualityAssessmentProfileDto`, `QualityIssueDto` | Detected issues, rule codes, affected sections, severity. | Linking quality warnings as validation findings in provenance. |

---

## 3. Provenance Architecture & Conventions

### 3.1 Offset Indexing Convention
- **Convention:** Zero-based character indexing in the normalized clean text produced by Module 03.
- **Range:** `[startOffset, endOffset)` where `startOffset` is inclusive and `endOffset` is exclusive.
- **Validation Invariants:**
  - `0 <= startOffset <= endOffset <= normalizedText.length()`.
  - `normalizedText.substring(startOffset, endOffset)` must match or contain the recorded evidence snippet.
- **Unavailable Offsets:** If a field was extracted via a heuristic or derived calculation without an exact text span (or in historical legacy documents), offsets are stored as `null` with status `UNAVAILABLE` or `NOT_CAPTURED`. Never fabricate offsets!

### 3.2 Evidence Statuses
- `AVAILABLE`: Exact source span, section, and text snippet verified.
- `PARTIAL`: Value extracted and section known, but exact character offsets not localized.
- `UNAVAILABLE`: Upstream module did not capture source metadata or field is derived.
- `AMBIGUOUS`: Multiple conflicting source occurrences detected.
- `INVALID`: Offset or snippet mismatch detected during integrity verification.
- `NOT_CAPTURED`: Historical legacy resume processed prior to Module 13 deployment.

### 3.3 Confidence Scoring Model (0–100)
- **Deterministic Scale:**
  - `80–100`: `HIGH`
  - `50–79`: `MODERATE`
  - `1–49`: `LOW`
  - `0` / Unassessed: `NOT_ASSESSED`
- **Scoring Dimensions:**
  - Source text verbatim match: +40 pts
  - Recognized section congruence: +20 pts
  - Validation rule pass without warnings: +20 pts
  - Deterministic rule (regex/taxonomy) vs heuristic fallback: +20 pts
  - Penalties: Ambiguity (-25 pts), missing source offset (-20 pts), conflicting evidence (-30 pts).
- **Disclaimer:** Rule-based evidence confidence only. Does not measure candidate qualification or predict hiring viability.

---

## 4. Implementation Plan

1. **Database Schema:** `V156_1__resume_intelligence_extraction_provenance.sql` and `schema.sql` (table `resume_extraction_provenances`).
2. **Domain Models & Enums:**
   - Package: `com.hyrrapp.modules.resumeintelligence.provenance`
   - Enums: `EvidenceStatus`, `TransformationType`, `ConfidenceLabel`, `ProvenanceEntityType`.
   - Models: `FieldProvenanceRecord`, `ResumeProvenanceProfile`, `ProvenanceEvaluationContext`.
   - DTOs: `FieldProvenanceRecordDto`, `ResumeProvenanceProfileDto`.
3. **Persistence Entity & Repository:**
   - `ResumeExtractionProvenanceEntity`
   - `ResumeExtractionProvenanceRepository`
4. **Engine & Services:**
   - `ResumeExtractionProvenanceEngine`: Collects and evaluates provenance across all upstream extractions.
   - `ResumeExtractionProvenanceService`: Orchestrates provenance retrieval, on-demand tracing, version lineage, and security scan validation.
5. **REST Endpoints:**
   - Wire into `CandidateResumeController.java`:
     - `GET /me/resumes/{id}/provenance`
     - `GET /me/resumes/{id}/versions/{versionNumber}/provenance`
     - `POST /me/resumes/{id}/provenance/recalculate`
6. **Frontend UI (Strict 4-File Rule):**
   - Update `resume-upload.api.js`, `resume-upload.html`, `resume-upload.css`, `resume-upload.js`.
7. **Automated Tests:**
   - Engine unit tests: `ResumeExtractionProvenanceEngineTest.java`
   - Security tests: `ResumeExtractionProvenanceSecurityTest.java`
   - Frontend tests: `resume-extraction-provenance.test.mjs`
   - Regression verification: Modules 01–13.

