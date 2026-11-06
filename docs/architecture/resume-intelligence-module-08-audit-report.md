# Resume Intelligence Architecture — Module 08 Audit Report
## Employment History & Career Record Extraction Engine

**Document Version:** 1.0.0  
**Status:** Audit Complete — Ready for Implementation  
**Module Name:** Module 08 — Employment History & Career Record Extraction  
**Date:** November 6, 2026  
**Audience:** Principal Software Architects, Senior Java 21 Engineers, Application Security Engineers, Frontend Engineers, QA Automation

---

### 1. Executive Summary

Module 08 implements deterministic, rule-based extraction and structuring of candidate employment histories and career records from uploaded resumes. Under the system's **strict Zero-AI mandate**, the engine must segment individual career entries, extract employer organizations, job titles, date ranges (start, end, current employment), work locations, employment arrangements, responsibilities, achievements, and contextual warnings without relying on LLMs or external geocoding/AI APIs.

This audit evaluates the existing repository components, determines reuse patterns from Modules 01–07, identifies technical gaps, defines persistence architecture, and maps out implementation tasks.

---

### 2. Existing System Inventory & Reuse Assessment

| Component | Repository Path | Current Status | Reuse Assessment |
|---|---|---|---|
| **Document Text Extraction (Module 03)** | `com.hyrrapp.modules.resumeintelligence.extraction` | Implemented | **Reusable**: Provides normalized text (`normalizedText`) with canonical line endings and clean character encoding. |
| **Parsing Domain & Versioning (Module 04)** | `com.hyrrapp.modules.resumeintelligence.versioning` | Implemented | **Reusable**: `ResumeVersion` and `ResumeParsingResultEntity` store version lineage, parser metadata, and synchronization contracts. |
| **Layout Adaptation Engine (Module 05)** | `com.hyrrapp.modules.resumeintelligence.layout` | Implemented | **Reusable**: Provides linearized column-unwrapped text (`adaptedText`), layout blocks, and reading-order reconstruction. |
| **FSM Section Recognition (Module 06)** | `com.hyrrapp.modules.resumeintelligence.section` | Implemented | **Reusable**: `SectionType.EXPERIENCE` provides boundary line ranges, heading match types, and raw section text for employment records. |
| **Contact Extraction & Persistence (Module 07)** | `com.hyrrapp.modules.resumeintelligence.contact` | Implemented | **Reusable Pattern**: Serves as architectural blueprint for fail-closed security, evidence models, persistence sync, and UI contracts. |
| **Candidate Profile Experiences** | `com.hyrrapp.modules.user.entity.UserExperience` | Implemented | **Reference Only**: Confirmed candidate profile records in `user_experiences`. As per specifications, Module 08 must **NOT** mutate `UserExperience` directly (reserved for Module 16 profile enrichment). |
| **Candidate Resume Controller** | `com.hyrrapp.modules.candidate.controller.CandidateResumeController` | Implemented | **Extensible**: Add `/me/resumes/{id}/experience` endpoints using `@Autowired(required = false)` service injection. |
| **Frontend Resume Upload Experience** | `frontend/app/user/resume-upload/` | Implemented (4 files) | **Extensible**: Add "Experience" KPI badge, "Work Experience" tab, record cards with responsibilities, achievements, and warnings adhering strictly to the 4-file rule. |

---

### 3. Gap Analysis for Module 08

1. **Section Isolation & Fallback**:
   - *Requirement*: Extract content under `SectionType.EXPERIENCE` (`Work Experience`, `Professional Experience`, `Employment History`, etc.). If no experience section is detected, fallback to deterministic body scanning without hallucinating records.
   - *Status*: Need `EmploymentSectionResolver` to extract the relevant section text blocks from Module 06's recognized sections.
2. **Deterministic Record Segmentation**:
   - *Requirement*: Segment contiguous employment sections into distinct, discrete career entries (supporting single company with multiple roles, promotions, multiline titles, missing dates, missing companies).
   - *Status*: Missing. Need `EmploymentRecordSegmenter` that analyzes date patterns, company/title boundaries, and paragraph breaks.
3. **Employer & Organization Extraction**:
   - *Requirement*: Identify employer names with corporate legal suffixes (`Inc.`, `LLC`, `Ltd`, `Corp`), contextual capitalization, and proximity heuristics, avoiding job titles, institutions, or project names.
   - *Status*: Missing. Need `EmployerExtractor`.
4. **Job Title Extraction**:
   - *Requirement*: Identify diverse job titles with seniority markers (`Senior`, `Lead`, `Principal`, `Staff`, `Manager`, `Director`), technical specializations, and abbreviations without hardcoding an exhaustive list.
   - *Status*: Missing. Need `JobTitleExtractor`.
5. **Employment Date Extraction & Normalization**:
   - *Requirement*: Extract date ranges (`Jan 2020 - Present`, `2018 - 2022`, `03/2021 – 08/2023`), split start and end dates, recognize current employment keywords (`Present`, `Current`, `Till date`, `Ongoing`), normalize to `YYYY-MM` or `YYYY`, and preserve original date text. Flag ambiguous dates (`03/04/2020`).
   - *Status*: Missing. Need `EmploymentDateExtractor`.
6. **Responsibilities & Achievements Disaggregation**:
   - *Requirement*: Extract bullet points and narrative paragraphs, preserving exact source wording, categorizing items with action verbs/metrics as achievements vs daily duties/responsibilities.
   - *Status*: Missing. Need `EmploymentContentExtractor`.
7. **Work Location & Employment Type Extraction**:
   - *Requirement*: Extract associated city/state/country/remote/hybrid and employment types (`Full-time`, `Part-time`, `Contract`, `Internship`) only when explicitly indicated in the record context.
   - *Status*: Missing. Need `EmploymentMetadataExtractor`.
8. **Persistence & Downstream Integration**:
   - *Requirement*: Store extracted employment records in `resume_experience_extractions` linked to `resume_versions`, with synchronization to `resume_parsing_results`.
   - *Status*: Missing table and entity. Need migration `V151_1__resume_intelligence_experience_extraction.sql`.

---

### 4. Persistence Architecture

Create `resume_experience_extractions` table linked to `resume_versions` (1:1 per version aggregate or 1:N per record):
To provide both atomic aggregation and query efficiency, we can model:
1. `resume_experience_extractions`: Aggregate table per resume version containing total record count, status, missing fields count, warnings, duration, and JSON payload of structured records.
2. Synchronize structured JSON into `resume_parsing_results.structured_payload` under key `"experience": { "records": [...] }`.

---

### 5. Architectural Boundaries & Non-Goals

1. **Zero-AI Rule**: No generative AI, regex guessing, or probabilistic models.
2. **No Total Experience Calculation**: Total years of experience calculation belongs exclusively to **Module 11**.
3. **No Skill Extraction / Taxonomy**: Skill canonicalization and matching belong to **Module 10**.
4. **No Direct Profile Mutation**: Candidate profile (`UserExperience`) remains immutable; Module 16 handles candidate-reviewed profile enrichment.
5. **No Network Outbound Calls**: Strictly zero external requests.
6. **Strict 4-File Frontend Rule**: Feature files in `frontend/app/user/resume-upload/` must remain exactly 4:
   - `resume-upload.html`
   - `resume-upload.css`
   - `resume-upload.js`
   - `resume-upload.api.js`

---

### 6. Implementation Plan & Sequencing

1. **Database Migration**:
   - Create `src/main/resources/db/manual/V151_1__resume_intelligence_experience_extraction.sql`.
   - Append to `src/main/resources/schema.sql`.
2. **Domain Models, Enums & DTOs**:
   - Package: `com.hyrrapp.modules.resumeintelligence.experience.*`
   - Enums: `ExperienceExtractionStatus`, `EmploymentType`, `LocationType`.
   - Models: `ExtractedExperienceRecord`, `ExtractedExperienceProfile`.
   - DTOs: `ExtractedExperienceRecordDto`, `ExtractedExperienceProfileDto`.
3. **Deterministic Extraction Engine**:
   - `EmploymentSectionResolver`: extracts candidate employment sections from Module 06 recognized sections.
   - `EmploymentDateExtractor`: handles month-year, year-only, numeric dates, ongoing markers (`Present`, `Current`), and ambiguity flags.
   - `EmployerExtractor`: extracts company names, filtering job titles and locations.
   - `JobTitleExtractor`: extracts job titles and seniority prefixes.
   - `EmploymentContentExtractor`: parses bullet points and narrative text into responsibilities and accomplishments.
   - `EmploymentMetadataExtractor`: extracts location (remote/hybrid/city) and employment type (full-time/contract/internship).
   - `EmploymentRecordSegmenter`: segments contiguous text blocks into discrete career entries.
   - `ResumeExperienceExtractionEngineImpl`: coordinates extraction and builds `ExtractedExperienceProfile`.
4. **Persistence & Service Layer**:
   - `ResumeExperienceExtractionEntity` & `ResumeExperienceExtractionRepository`.
   - `ResumeExperienceExtractionService` & `ResumeExperienceExtractionServiceImpl`.
   - Fail-closed malware check, IDOR authorization, transaction management, sync to `resume_parsing_results`.
5. **REST API Endpoints**:
   - In `CandidateResumeController.java`:
     - `GET /api/v1/candidates/me/resumes/{id}/experience`
     - `GET /api/v1/candidates/me/resumes/{id}/versions/{versionNumber}/experience`
     - `POST /api/v1/candidates/me/resumes/{id}/extract-experience`
6. **Frontend UI Integration**:
   - Update `resume-upload.api.js`: add API methods.
   - Update `resume-upload.html`: add Experience KPI badge, tab, and experience container.
   - Update `resume-upload.css`: add styles for experience cards, date badges, bullet list, and warnings.
   - Update `resume-upload.js`: state management, rendering, tab toggling, manual trigger button.
7. **Automated Testing**:
   - Frontend tests: `frontend/tests/resume-experience-extraction.test.mjs`.
   - Backend Unit tests: `ResumeExperienceExtractionEngineTest.java`.
   - Backend Security & Service tests: `ResumeExperienceExtractionSecurityTest.java`.
   - Cumulative regression check across Modules 01–08.
8. **Documentation**:
   - Generate `docs/architecture/resume-intelligence-module-08-completion-report.md`.

