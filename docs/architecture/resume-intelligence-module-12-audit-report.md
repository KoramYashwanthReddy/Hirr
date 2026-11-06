# Pre-Implementation Audit Report: Module 12 — Resume Quality Assessment & Completeness Validation

**Date:** 2026-11-06  
**System:** HirrApp Enterprise Resume Intelligence & Profile Enrichment  
**Module:** 12 — Resume Quality Assessment & Completeness Validation  
**Author:** Principal Software Architect, Senior Java 21 Engineer, Application Security Engineer  

---

## 1. Executive Summary

Module 12 introduces a deterministic, rule-based Resume Quality Assessment and Completeness Validation Engine. Unlike earlier modules (02 through 11), Module 12 **does not extract or parse text**; instead, it consumes and evaluates the extracted domain models from Modules 03 through 11 to audit completeness, detect data deficiencies, categorize quality issues by severity (`INFO`, `WARNING`, `ERROR`, `CRITICAL`), compute a transparent, non-AI completeness score, and supply actionable recommendations to candidates and recruiters.

This audit evaluates:
1. Reusable extracted entities and models across Modules 03–11.
2. Rule engine design and deterministic evaluation conditions across all 9 quality categories.
3. Transparent completeness scoring algorithm (weighted category scoring, penalizing missing mandatory sections while gracefully handling optional sections).
4. Distinguishing missing data in the resume source vs. unextracted data due to incomplete prerequisite module runs.
5. Persistence strategy (`resume_quality_assessments` table and immutable resume-version association).
6. REST API contracts in `CandidateResumeController`.
7. Frontend dashboard extension adhering to the strict 4-file UI rule in `frontend/app/user/resume-upload/`.
8. Security boundaries (IDOR prevention, quarantine blocking, tenant isolation).

---

## 2. Upstream Reusable Components & Data Inventory

| Upstream Module | Component / Model | Data Evaluated by Module 12 Quality Rules |
|---|---|---|
| **Module 02** | `UserDocument`, `ResumeIngestionConfigDto` | Document file attributes, security scan status, mime type, corruption, quarantine checks. |
| **Module 03** | `DocumentTextExtractionService`, `ExtractionResult` | Clean normalized text presence, character/word counts, extraction status, OCR necessity flags. |
| **Module 04** | `ResumeVersion`, `ResumeParsingResultEntity` | Version lineage, immutable version number, document-version binding, overall parsing status. |
| **Module 05** | `ResumeFormatCompatibilityService`, `LayoutAdaptationResultDto` | Multi-column vs single-column adaptation, structural reading blocks, unclassified text fragments. |
| **Module 06** | `ResumeSectionRecognitionService`, `SectionRecognitionResultDto` | Section presence (Contact, Summary, Experience, Education, Skills, Certifications, Projects, Languages), empty sections, preamble text. |
| **Module 07** | `ResumeContactExtractionService`, `ExtractedContactProfileDto` | Name presence, email format validation, phone presence, location/address, LinkedIn/GitHub links. |
| **Module 08** | `ResumeExperienceExtractionService`, `ExtractedExperienceProfileDto` | Employment records count, missing company/job title, empty descriptions, missing responsibilities/achievements. |
| **Module 09** | `ResumeQualificationsExtractionService`, `ExtractedQualificationsProfileDto` | Education records (missing degree/institution), certifications (missing issuer), projects (missing description/technologies), languages (missing proficiency). |
| **Module 10** | `ResumeSkillCanonicalizationService`, `ResumeSkillCanonicalizationProfileDto` | Canonical skills count, empty skills section, ambiguous terms requiring resolution, unrecognized terms. |
| **Module 11** | `ResumeEmploymentTimelineService`, `ResumeEmploymentTimelineProfileDto` | Missing/invalid/inverted dates, insufficient date precision, overlapping employment periods, employment timeline gaps, gross vs. distinct coverage. |

### Invariant:
Module 12 will NEVER duplicate extraction or re-parse text. If a prerequisite service has not been run, Module 12 identifies the category as `UNAVAILABLE` rather than falsely asserting that the candidate lacks the qualification.

---

## 3. Deterministic Quality Rules Specification

Every rule has a unique, immutable `ruleCode`, associated `AssessmentCategory`, default `AssessmentSeverity`, and actionable `recommendation`.

### 3.1 Contact Information (`CONTACT_INFORMATION`)
- `CONT_NAME_MISSING`: Candidate full name could not be identified (`ERROR`). Recommendation: "Add candidate full name at top of resume."
- `CONT_EMAIL_MISSING`: No email address extracted (`ERROR`). Recommendation: "Provide a valid email address for recruiter communication."
- `CONT_EMAIL_INVALID`: Email does not conform to RFC standard regex (`ERROR`). Recommendation: "Verify email address formatting."
- `CONT_PHONE_MISSING`: No phone number extracted (`WARNING`). Recommendation: "Add a phone number to facilitate interview scheduling."
- `CONT_LOCATION_MISSING`: Location / city / state not detected (`INFO`). Recommendation: "Include candidate city, state, or country for geographic matching."
- `CONT_LINKS_MISSING`: No professional links (LinkedIn, GitHub, portfolio) found (`INFO`). Recommendation: "Consider adding links to GitHub, LinkedIn, or portfolio."

### 3.2 Professional Summary (`PROFESSIONAL_SUMMARY`)
- `SUMM_SECTION_MISSING`: No summary or career objective section detected (`INFO`). Recommendation: "Consider adding a concise professional summary highlighting your core expertise."
- `SUMM_CONTENT_EMPTY`: Summary section detected but contains no substantive text (`WARNING`). Recommendation: "Add content to the summary section or remove the heading."
- `SUMM_TOO_BRIEF`: Summary text is under 15 words (`INFO`). Recommendation: "Expand the summary to outline key achievements and domain focus."

### 3.3 Skills (`SKILLS`)
- `SKILL_NONE_EXTRACTED`: No skills extracted from the resume (`WARNING`). Recommendation: "Add a dedicated Skills section highlighting your core technical competencies and tools."
- `SKILL_SECTION_EMPTY`: Skills section detected but 0 canonical or recognized skills extracted (`WARNING`). Recommendation: "List specific technologies, languages, and tools using standard industry terminology."
- `SKILL_AMBIGUOUS_DETECTED`: One or more skill terms matched multiple candidate taxonomy items (`INFO`). Recommendation: "Clarify ambiguous acronyms or terms."

### 3.4 Employment History & Timeline (`EMPLOYMENT_HISTORY`)
- `EMP_RECORDS_EMPTY`: No employment history records extracted (`WARNING`). Recommendation: "Add relevant work experience, internships, or professional employment history."
- `EMP_COMPANY_MISSING`: One or more roles lack an identified employer / company name (`ERROR`). Recommendation: "Ensure each role clearly lists the employer name."
- `EMP_TITLE_MISSING`: One or more roles lack an identified job title (`ERROR`). Recommendation: "Ensure each role clearly lists the job title or designation."
- `EMP_DATE_MISSING`: One or more roles lack start or end dates (`WARNING`). Recommendation: "Provide employment start and end dates (e.g. Month Year) for each position."
- `EMP_DATE_INVALID`: Date range is invalid or start date is after end date (`ERROR`). Recommendation: "Correct chronological order of employment dates."
- `EMP_DATE_AMBIGUOUS`: Date formatting is ambiguous (`WARNING`). Recommendation: "Use unambiguous date formats such as 'Month YYYY' or 'YYYY-MM'."
- `EMP_BULLETS_EMPTY`: A role lacks responsibilities or achievement bullet points (`WARNING`). Recommendation: "Include descriptive bullet points highlighting duties and achievements."
- `EMP_OVERLAP_DETECTED`: Overlapping concurrent employment intervals detected (`INFO`). Recommendation: "Review concurrent roles to ensure dates accurately reflect overlapping engagements."
- `EMP_GAP_DETECTED`: Career timeline gap of 6+ months detected between active positions (`INFO`). Recommendation: "A gap in employment coverage was detected; review dates to ensure all roles are accounted for."

### 3.5 Education (`EDUCATION`)
- `EDU_RECORDS_EMPTY`: No education records extracted (`INFO`). Recommendation: "Include degrees, universities, colleges, or formal education credentials."
- `EDU_DEGREE_MISSING`: Education entry missing qualification or degree name (`WARNING`). Recommendation: "Ensure each education entry specifies the degree or certificate earned."
- `EDU_INSTITUTION_MISSING`: Education entry missing institution name (`WARNING`). Recommendation: "Ensure the university, college, or institution name is clearly stated."

### 3.6 Certifications (`CERTIFICATIONS`)
- `CERT_NAME_MISSING`: Certification entry detected without a valid credential name (`WARNING`). Recommendation: "Specify the full official title of the certification."

### 3.7 Projects (`PROJECTS`)
- `PROJ_NAME_MISSING`: Project entry missing project title (`WARNING`). Recommendation: "Provide a clear title for each listed project."
- `PROJ_DESC_EMPTY`: Project entry has no description of responsibilities or tech stack (`INFO`). Recommendation: "Describe the scope, architecture, and technologies used in the project."

### 3.8 Languages (`LANGUAGES`)
- `LANG_NAME_MISSING`: Language entry missing language name (`WARNING`). Recommendation: "Specify the language name."

### 3.9 Document Structure (`DOCUMENT_STRUCTURE`)
- `DOC_TEXT_EMPTY`: Document normalized text is empty or under 50 characters (`CRITICAL`). Recommendation: "Re-upload a valid document with extractable text or use OCR for scanned PDFs."
- `DOC_LOW_TEXT`: Document has very low character count (< 200 characters) (`WARNING`). Recommendation: "Verify the document contains complete resume text."
- `DOC_UNCLASSIFIED_BLOCKS`: High percentage of text resides outside recognized resume sections (`INFO`). Recommendation: "Ensure standard section headings (Experience, Education, Skills) are clearly formatted."

---

## 4. Transparent Completeness Scoring Model

The score evaluates **information completeness and structural soundness** out of 100 points:

| Category | Weight | Evaluated Completeness Criteria |
|---|---|---|
| **Contact Information** | 20 pts | Full Name (8), Valid Email (8), Phone (4) |
| **Employment History** | 30 pts | Experience records present (10), Valid Companies (5), Valid Titles (5), Valid Dates (5), Responsibilities/Achievements (5) |
| **Skills** | 20 pts | Skills present (10), 3+ Canonical Skills (5), Clear Category Grouping (5) |
| **Education** | 15 pts | Education records present (7), Degree specified (4), Institution specified (4) |
| **Document Structure** | 15 pts | Usable text length (5), Recognized section structure (5), No critical formatting blocks (5) |
| **Optional Bonus/Context** | *Optional* | Summary, Certifications, Projects, and Languages do not penalize core score if absent, but grant small completeness bonuses up to 100 maximum. |

### Score Interpretation Thresholds:
- **85 – 100:** `COMPLETE` ("High Completeness — All critical sections and metadata present")
- **70 – 84:** `MOSTLY_COMPLETE` ("Substantially Complete — Minor fields or optional sections missing")
- **50 – 69:** `NEEDS_REVIEW` ("Action Needed — Important fields or sections require candidate review")
- **0 – 49:** `INSUFFICIENT_DATA` ("Incomplete — Essential contact, experience, or structural text is absent")

---

## 5. Persistence & Schema Design

Table: `resume_quality_assessments`
- `id BIGSERIAL PRIMARY KEY`
- `resume_version_id BIGINT NOT NULL UNIQUE REFERENCES resume_versions(id) ON DELETE CASCADE`
- `document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE`
- `candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE`
- `status VARCHAR(50) NOT NULL` (`COMPLETE`, `MOSTLY_COMPLETE`, `NEEDS_REVIEW`, `INSUFFICIENT_DATA`)
- `overall_score INT NOT NULL DEFAULT 0`
- `rule_set_version VARCHAR(20) NOT NULL DEFAULT 'v1.0'`
- `passed_rules_count INT NOT NULL DEFAULT 0`
- `failed_rules_count INT NOT NULL DEFAULT 0`
- `skipped_rules_count INT NOT NULL DEFAULT 0`
- `total_issues_count INT NOT NULL DEFAULT 0`
- `critical_issues_count INT NOT NULL DEFAULT 0`
- `error_issues_count INT NOT NULL DEFAULT 0`
- `warning_issues_count INT NOT NULL DEFAULT 0`
- `info_issues_count INT NOT NULL DEFAULT 0`
- `category_results_json TEXT`
- `issues_json TEXT`
- `recommendations_json TEXT`
- `duration_ms BIGINT DEFAULT 0`
- `calculated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP`

Migration: `V155_1__resume_intelligence_quality_assessment.sql`  
Schema updates in `schema.sql` appended with `^^^`.

---

## 6. REST API Endpoints

Add to `CandidateResumeController`:
- `GET /api/v1/candidates/me/resumes/{id}/quality-assessment`
- `GET /api/v1/candidates/me/resumes/{id}/versions/{versionNumber}/quality-assessment`
- `POST /api/v1/candidates/me/resumes/{id}/quality-assessment/recalculate`

---

## 7. Frontend Integration Plan

Adheres strictly to the 4-file UI rule in `frontend/app/user/resume-upload/`:
- `resume-upload.api.js`: Add `getResumeQualityAssessment(docId)`, `getResumeVersionQualityAssessment(docId, version)`, `calculateResumeQualityAssessment(docId)`.
- `resume-upload.html`: Add `#ru-kpi-quality-score`, `#ru-kpi-quality-issues` to KPI bar; add `#ru-tab-quality` tab button; add `#ru-quality-box` viewer container; add `#ru-assess-quality-btn` in modal footer.
- `resume-upload.css`: Styling for score gauge / progress card, 9 category health cards, severity pills (`CRITICAL`, `ERROR`, `WARNING`, `INFO`), filterable issues list, recommendation cards, and disclaimer banner.
- `resume-upload.js`: Tab switching, calculation trigger handler, and `renderExtractedQualityAssessment(dataOrContainer)`.

---

## 8. Automated Testing Strategy

1. `ResumeQualityAssessmentEngineTest`: Tests each of the 9 rule categories, missing vs. invalid distinctions, score calculation boundaries, skipped rules on unavailable upstream dependencies, and deterministic reproducibility.
2. `ResumeQualityAssessmentSecurityTest`: IDOR isolation, quarantine enforcement, missing document, and unauthenticated access checks.
3. `resume-quality-assessment.test.mjs`: API client methods, empty state rendering, category health card rendering, severity badges, and score displays.
4. Cumulative regression verification across Modules 01–12.

