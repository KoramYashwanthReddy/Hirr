# Module 06: Finite-State-Machine Resume Section Recognition — Completion Report

**Application:** HirrApp Enterprise Resume Intelligence & Profile Enrichment  
**Module:** Module 06 — Finite-State-Machine Resume Section Recognition  
**Status:** COMPLETE & VERIFIED  
**Date:** November 2026  
**Security & Architecture Rule:** Deterministic processing; ZERO AI / LLM / external generative APIs.

---

## 1. Executive Summary

Module 06 implements the **Finite-State-Machine (FSM) Resume Section Recognition Engine** for HirrApp's Enterprise Resume Intelligence & Profile Enrichment platform. Building directly on Module 01 (Architecture Readiness), Module 02 (Secure Resume Ingestion & Validation), Module 03 (Deterministic Text Extraction & Normalization), Module 04 (Domain Persistence & Immutable Versioning), and Module 05 (Layout Adaptation & Linearization), this engine identifies canonical resume sections from normalized, linearized text streams and segments them into structured, order-preserved sections with precise line boundaries.

### Key Capabilities Delivered:
1. **Deterministic Finite-State Machine (FSM):** Transitions smoothly through `INITIAL -> PREAMBLE -> IN_SECTION -> COMPLETED`, preserving raw content, source ordering, and line ranges (`startLine`, `endLine`, `lineCount`).
2. **Controlled Heading Dictionary & Synonyms:** Maps heading candidates to 18 canonical `SectionType`s across hundreds of verified variations, bullet markers (`•`, `-`), numbers (`1.`, `A.`), and markdown prefixes (`##`).
3. **Strict False-Positive Prevention:** Eliminates narrative false positives (e.g. conversational prose containing "experience" or "education") by rejecting lines with terminal punctuation (`.`, `?`, `!`, `;`), lines exceeding 6 words, or lines beginning with pronouns/action verbs (`I have`, `My education`, `Responsible for`, `Developed`).
4. **Preamble & Unclassified Content Preservation:** Candidate contact details appearing before the first explicit section heading are classified as `SectionType.CONTACT` (if contact markers exist) or `SectionType.PREAMBLE`, ensuring zero data loss.
5. **Repeated Section & Diagnostic Warning Handling:** Multiple occurrences of the same section type (e.g. distinct "Skills" or "Work Experience" blocks) are preserved sequentially without overwriting, and diagnostic warnings are logged.
6. **Essential Section Verification:** Automatically detects missing core sections (`EXPERIENCE`, `SKILLS`, `EDUCATION`) and provides actionable feedback.
7. **Downstream Contract Synchronization:** Automatically synchronizes section status and detected section lists with `resume_parsing_results`.

The entire engine executes **100% deterministically** using Java 21, Spring Boot, Spring Data JPA, and PostgreSQL, strictly adhering to the **Zero-AI mandate**.

---

## 2. Architecture & Domain Model

```
ResumeVersion (resume_versions)
       │ 1
       │
       ▼ 1
ResumeSectionRecognitionEntity (resume_section_recognitions)
  ├── status: COMPLETED | COMPLETED_WITH_WARNINGS | EMPTY_INPUT | FAILED
  ├── engine_version: "1.0.0"
  ├── sections_count: Integer
  ├── sections_detected: "CONTACT,SUMMARY,SKILLS,EXPERIENCE,EDUCATION"
  ├── sections_json: [
  │     {
  │       orderIndex: 0,
  │       sectionType: "CONTACT",
  │       originalHeading: "John Doe",
  │       normalizedHeading: "contact",
  │       headingMatchType: "PREAMBLE",
  │       confidenceScore: 0.95,
  │       startLineNumber: 1,
  │       endLineNumber: 3,
  │       lineCount: 3,
  │       content: "john.doe@example.com | 555-0199"
  │     },
  │     {
  │       orderIndex: 1,
  │       sectionType: "EXPERIENCE",
  │       originalHeading: "PROFESSIONAL EXPERIENCE",
  │       normalizedHeading: "experience",
  │       headingMatchType: "EXACT_DICTIONARY",
  │       confidenceScore: 1.0,
  │       startLineNumber: 4,
  │       endLineNumber: 20,
  │       lineCount: 17,
  │       content: "Principal Engineer at Acme Corp..."
  │     }
  │   ]
  ├── unclassified_content: TEXT
  ├── warnings: TEXT
  └── duration_ms: BIGINT
```

### 2.1 Enums & Data Structures
- **`SectionType` (`com.hyrrapp.modules.resumeintelligence.section.enums.SectionType`)**:
  - `CONTACT`, `SUMMARY`, `OBJECTIVE`, `SKILLS`, `EXPERIENCE`, `EDUCATION`, `CERTIFICATIONS`, `PROJECTS`, `LANGUAGES`, `ACHIEVEMENTS`, `AWARDS`, `PUBLICATIONS`, `VOLUNTEER`, `MEMBERSHIPS`, `REFERENCES`, `ADDITIONAL`, `PREAMBLE`, `UNKNOWN`.
- **`FsmState` (`com.hyrrapp.modules.resumeintelligence.section.enums.FsmState`)**:
  - `INITIAL`, `PREAMBLE`, `IN_SECTION`, `COMPLETED`, `FAILED`.
- **`RecognitionStatus` (`com.hyrrapp.modules.resumeintelligence.section.enums.RecognitionStatus`)**:
  - `COMPLETED`, `COMPLETED_WITH_WARNINGS`, `EMPTY_INPUT`, `FAILED`.
- **`HeadingMatchType` (`com.hyrrapp.modules.resumeintelligence.section.enums.HeadingMatchType`)**:
  - `EXACT_DICTIONARY`, `SYNONYM_DICTIONARY`, `COLON_TERMINATED`, `PREFIXED_PATTERN`, `STRUCTURAL_LAYOUT`, `PREAMBLE`.

---

## 3. Database Persistence & Migrations

### 3.1 Migration Artifacts
- **Migration Script**: `src/main/resources/db/manual/V149_1__resume_intelligence_section_recognition.sql`
- **Cumulative Schema**: Appended to `src/main/resources/schema.sql` with the canonical `^^^` delimiter.

### 3.2 Table Definition: `resume_section_recognitions`
- `id BIGSERIAL PRIMARY KEY`
- `resume_version_id BIGINT NOT NULL UNIQUE` (FK to `resume_versions` on delete cascade)
- `document_id BIGINT NOT NULL` (FK to `user_documents` on delete cascade)
- `candidate_id BIGINT NOT NULL` (FK to `users` on delete cascade)
- `engine_version VARCHAR(50) NOT NULL`
- `status VARCHAR(50) NOT NULL`
- `sections_count INT NOT NULL DEFAULT 0`
- `sections_detected TEXT`
- `sections_json TEXT`
- `unclassified_content TEXT`
- `warnings TEXT`
- `duration_ms BIGINT NOT NULL DEFAULT 0`
- `recognized_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP`
- Indexes: `idx_resume_section_version`, `idx_resume_section_candidate`, `idx_resume_section_doc`.

---

## 4. Controlled Dictionary & FSM Engine Algorithms

### 4.1 False-Positive Filtering Heuristics
Before checking the dictionary, candidate lines pass through three strict filtering gates:
1. **Length Gate:** Line length must be between 3 and 60 characters and have $\le 6$ words.
2. **Terminal Punctuation Gate:** Headings do not end in `.`, `?`, `!`, or `;`. Any line with terminal sentence punctuation is classified as narrative prose.
3. **Conversational Prose Gate:** Lines starting with conversational pronouns or action verbs (e.g., `I `, `My `, `Our `, `Responsible for `, `Managed `, `Built `) are immediately rejected as headings.

### 4.2 FSM State Machine Transitions
- **`INITIAL`**: Starting state. When non-blank content is encountered, if it is not a heading, transition to `PREAMBLE`. If a heading, transition to `IN_SECTION`.
- **`PREAMBLE`**: Collects top-of-resume text (name, address, links). When the first recognized heading arrives, the preamble is flushed and classified as `CONTACT` (if contact indicators like `@` or phone formats are detected) or `PREAMBLE`. Transition to `IN_SECTION`.
- **`IN_SECTION`**: Accumulates body lines into the current active section. When a new valid heading arrives, the current section is built, line boundaries are stamped, and a new section is initiated.
- **`COMPLETED`**: At EOF, any trailing active section or preamble is finalized and built. Repeated and missing essential sections are computed and logged.

---

## 5. REST API Endpoints

Exposed in `com.hyrrapp.modules.candidate.controller.CandidateResumeController`:

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/v1/candidates/me/resumes/{id}/sections` | Retrieves cached section recognition for the active resume version, triggering FSM if not yet processed |
| `GET` | `/api/v1/candidates/me/resumes/{id}/versions/{versionNumber}/sections` | Retrieves section recognition for a specific historical version |
| `POST` | `/api/v1/candidates/me/resumes/{id}/recognize-sections` | Explicitly triggers or re-runs deterministic section recognition |

---

## 6. Frontend Candidate UI Integration

Implemented strictly conforming to the **4-file feature directory rule** in `frontend/app/user/resume-upload/`:
- `resume-upload.html`:
  - Added `#ru-kpi-sections` counter chip in the KPI metrics grid.
  - Added `#ru-tab-sections` ("Recognized Sections (FSM)") view switch button.
  - Added `#ru-sections-box` container for rendering section cards.
  - Added `#ru-recognize-sections-btn` ("🔍 Recognize Sections") action button.
- `resume-upload.css`:
  - Added styles for `.ru-sections-box`, `.ru-section-card`, `.ru-section-header-bar`, `.ru-section-pill`, `.ru-section-meta-pill`, and `.ru-section-body`.
  - Added 18 canonical section color schemes (`.ru-sec-contact`, `.ru-sec-skills`, `.ru-sec-experience`, `.ru-sec-education`, `.ru-sec-certifications`, `.ru-sec-projects`, etc.).
- `resume-upload.api.js`:
  - Added `getResumeSections(resumeId)`.
  - Added `getResumeVersionSections(resumeId, versionNumber)`.
  - Added `recognizeResumeSections(resumeId)`.
- `resume-upload.js`:
  - Integrated `currentSectionsData` in `ResumeUploadController`.
  - Added tab switching, dynamic card rendering, confidence scoring, line range display, and manual trigger binding.
  - Displayed `sectionsCount` chip in version history cards.

---

## 7. Verification & Automated Test Results

### 7.1 Backend Test Suites
- **`ResumeSectionFsmEngineTest` (9 tests, 100% pass):**
  - Canonical section types recognition.
  - Heading normalization & format variations (colons, markdown `##`, bullets `•`, numbers `1.`).
  - False-positive prevention on narrative prose sentences.
  - Repeated sections preservation without overwriting.
  - Missing essential sections diagnostic detection.
  - Single-block and unclassified document handling.
  - Empty and short text handling.
  - Layout adaptation model input integration.
  - Deterministic execution guarantee across multiple runs.
- **`ResumeSectionRecognitionSecurityTest` (8 tests, 100% pass):**
  - Unauthenticated access blocked (`AccessDeniedException`).
  - Cross-candidate IDOR prevention on recognition.
  - Cross-candidate IDOR prevention on retrieval.
  - Fail-closed security blocking for `INFECTED` documents.
  - Fail-closed security blocking for `QUARANTINED` and `SCAN_FAILED` documents.
  - Inactive (`active = false`) document rejection (`BadRequestException`).
  - Missing document rejection (`ResourceNotFoundException`).
  - Successful recognition, persistence, and parsing contract sync.
  - Document and historical version retrieval.
- **Cumulative Regression across Modules 01 to 06:**
  - **79 out of 79 backend tests passed** with 0 failures, 0 errors, 0 skips.

### 7.2 Frontend Test Suite
- **`frontend/tests/resume-section-recognition.test.mjs`:**
  - API client endpoint and query param validation.
  - Controller state and section card rendering.
  - Version history chip rendering.
- **Cumulative Frontend Test Suite (`node --test frontend/tests/resume-*.test.mjs`):**
  - **70 out of 70 frontend tests passed** across all 25 suites.

---

## 8. Compliance & Non-Functional Requirements

1. **Deterministic / Zero-AI Compliance:** Zero calls to external LLMs, probabilistic parsers, or generative APIs. 100% deterministic rules, controlled dictionary, and finite-state machine.
2. **Security & Multitenancy:** Strict candidate ownership enforcement; fail-closed malware protection; prevention of cross-candidate IDOR.
3. **Preservation of Existing Work:** No modifications to existing billing, OAuth, calendar, or admin implementations. Strictly adhered to the 4-file frontend rule.
4. **Scope Boundaries Respected:** Contact entity extraction (Module 07), work history date/role extraction (Module 08), education parsing (Module 09), and skill taxonomy classification (Module 10) were intentionally not implemented in Module 06.

