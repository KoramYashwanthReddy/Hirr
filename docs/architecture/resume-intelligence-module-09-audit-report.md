# Module 09 Audit Report — Education, Certification, Project & Language Extraction

## 1. Executive Summary

This audit report evaluates the existing HirrApp architecture and repository for **Module 09 — Education, Certification, Project & Language Extraction**, adhering to the finalized 25-module enterprise roadmap.

Module 09 extends HirrApp's deterministic extraction pipeline to capture four structured qualification categories:
1. **Education History**: Degrees, fields of study, institutions, locations, dates/graduation, current-study indicator, grades/GPA/CGPA/percentages, distinctions, and descriptions.
2. **Certifications & Professional Credentials**: Credential names, issuing organizations, issue/expiration dates, credential IDs, credential URLs, and status.
3. **Projects**: Project names, descriptions, responsibilities, explicitly extracted technologies, repository/demo/project URLs, and dates.
4. **Languages**: Spoken/written languages, proficiency levels, separate linguistic skill levels (reading/writing/speaking/listening), and native-speaker indicators.

---

## 2. Repository Component Inventory & Classification

| Component | Repository Location | Status | Assessment & Integration Plan |
| :--- | :--- | :--- | :--- |
| **Normalized Document Text (Module 03)** | `com.hyrrapp.modules.resumeintelligence.extraction` | Implemented & Reusable | Provides deterministic normalized plain text and line indices. |
| **Parsing Results & Versioning (Module 04)** | `com.hyrrapp.modules.resumeintelligence.versioning` | Implemented & Reusable | Provides `ResumeVersion`, `ResumeVersionService`, and downstream sync to `resume_parsing_results`. |
| **Layout Adaptation (Module 05)** | `com.hyrrapp.modules.resumeintelligence.layout` | Implemented & Reusable | Linearizes columns and tables so qualification blocks maintain reading order. |
| **Section Recognition (Module 06)** | `com.hyrrapp.modules.resumeintelligence.section` | Implemented & Reusable | Explicitly recognizes `EDUCATION`, `CERTIFICATIONS`, `PROJECTS`, and `LANGUAGES` sections via FSM. |
| **Contact & Experience Extraction (Modules 07, 08)** | `com.hyrrapp.modules.resumeintelligence.contact`, `experience` | Implemented & Reusable | Patterns for deterministic regex date extraction, bullet disaggregation, and fail-closed security. |
| **Profile Domain Entities** | `com.hyrrapp.modules.user.entity` | Implemented (Read-Only) | `UserEducation`, `UserCertification`, and `UserProject` represent candidate-confirmed profile data. As per architectural boundaries, Module 09 does NOT overwrite candidate profile entities directly (owned by Module 16). |
| **Education Level Taxonomy** | `com.hyrrapp.modules.jobs.taxonomy.enums` | Implemented & Reusable | `EducationLevelClassification` can be referenced for standardized degree classifications. |
| **REST APIs** | `com.hyrrapp.modules.candidate.controller.CandidateResumeController` | Partially Implemented | Exposes resume, version, section, contact, and experience endpoints. Missing qualifications extraction endpoints. |
| **Frontend UI** | `frontend/app/user/resume-upload/` | Partially Implemented | Contains the 4-file feature directory with Text, Layout, Sections, Contact, and Experience tabs. Missing Qualifications/Education/Certifications/Projects/Languages tabs and views. |
| **Database Persistence** | `src/main/resources/schema.sql`, `db/manual/` | Missing | Requires `resume_qualification_extractions` table and migration `V152_1__resume_intelligence_qualifications_extraction.sql`. |

---

## 3. Detailed Gap Analysis & Technical Design

### 3.1 Extraction Engines
- **`EducationExtractor`**:
  - Degree identification: Common prefixes and acronyms (`B.S.`, `B.Tech`, `B.A.`, `M.S.`, `M.Tech`, `MBA`, `Ph.D.`, `Diploma`, `Associate`, `High School`).
  - Institution extraction: Keyword markers (`University`, `College`, `Institute`, `School`, `Academy`, `Polytechnic`).
  - Field of Study: Extracted from `in [Field]` or `of [Field]` or trailing major keywords (`Computer Science`, `Electrical Engineering`, `Business Administration`).
  - Dates: Integrates date extractor for graduation year (`2020`), date ranges (`2016 - 2020`), or ongoing study (`Expected May 2025`, `2022 - Present`).
  - Grades: Regex extraction of `GPA: X.XX`, `CGPA: X.XX/10`, `XX.X%`, `First Class with Distinction`. Preserves original format without conversion.
- **`CertificationExtractor`**:
  - Certification naming: Matches credential titles (`AWS Certified Solutions Architect`, `Oracle Certified Professional Java SE 17 Developer`, `PMP`, `Scrum Master`, `CompTIA Security+`).
  - Issuing organization: Matches known issuers (`Amazon Web Services`, `AWS`, `Oracle`, `Microsoft`, `Google Cloud`, `Cisco`, `Project Management Institute`, `Coursera`, `Udemy`, `edX`).
  - Dates: Parses issue dates and expiration dates (`Issued Jan 2023 - Expires Jan 2026`).
  - URLs & IDs: Extracts credential IDs and verification URLs. Does NOT fetch external URLs.
- **`ProjectExtractor`**:
  - Project boundaries: Title, dates, technology stacks, descriptions, and bulleted deliverables.
  - Technologies: Extracts explicitly mentioned programming languages and frameworks (`Java`, `Spring Boot`, `PostgreSQL`, `React`, `Docker`). Zero synthetic inference or matching against job requirements.
  - Project Links: Extracts GitHub, GitLab, Bitbucket, and live demo URLs. Treated strictly as untrusted input.
- **`LanguageExtractor`**:
  - Differentiates spoken/written human languages (e.g., `English`, `Spanish`, `French`, `German`, `Hindi`, `Mandarin`, `Japanese`, `Arabic`) from programming languages (e.g., `Java`, `Python`, `C++`, `SQL`).
  - Proficiency extraction: Preserves raw text (`Native`, `Fluent`, `Professional Working`, `Bilingual`, `Intermediate`, `Basic`). Captures separate writing/speaking/reading skills when specified.
  - Never infers proficiency from candidate demographics.

### 3.2 Database Persistence
New table `resume_qualification_extractions`:
- `resume_version_id` (BIGINT UNIQUE FK)
- `document_id` (BIGINT FK)
- `candidate_id` (BIGINT FK)
- `status` (VARCHAR 50)
- `education_count`, `certifications_count`, `projects_count`, `languages_count` (INTEGER)
- `education_json`, `certifications_json`, `projects_json`, `languages_json` (TEXT)
- `warnings` (TEXT)
- `duration_ms` (BIGINT)
- `extracted_at` (TIMESTAMP)

### 3.3 Security & Boundaries
- Strict **Zero-AI rule**: Deterministic regular expressions, word lists, and finite state parsing.
- Strict **SSRF prevention**: No outbound HTTP requests to verify university websites, repository URLs, or credentials.
- Strict **Fail-closed policy**: Reject requests if user is unauthenticated or document is quarantined (`INFECTED`, `QUARANTINED`, `SCAN_FAILED`).
- Strict **4-file frontend rule**: All UI changes contained strictly within `resume-upload.html`, `resume-upload.css`, `resume-upload.api.js`, and `resume-upload.js`.

---

## 4. Implementation Plan

1. **Database Schema & Migrations**: Create `V152_1__resume_intelligence_qualifications_extraction.sql` and update `schema.sql`.
2. **Domain Models, Enums & DTOs**: Create enums, domain models, entity, repository, and DTOs in `com.hyrrapp.modules.resumeintelligence.qualifications.*`.
3. **Extraction Engines**: Build `EducationExtractor`, `CertificationExtractor`, `ProjectExtractor`, `LanguageExtractor`, and coordinator `ResumeQualificationsExtractionEngine`.
4. **Service & Version Integration**: Implement `ResumeQualificationsExtractionService` with security validation, persistence, and sync to `ResumeParsingResultEntity`. Update `ResumeVersionDto` and `ResumeVersionServiceImpl`.
5. **REST API Endpoints**: Expose `/api/v1/candidates/me/resumes/{id}/qualifications` and related endpoints in `CandidateResumeController`.
6. **Frontend Integration**: Update `resume-upload.html`, `resume-upload.css`, `resume-upload.api.js`, and `resume-upload.js` with tabs for Education, Certifications, Projects, and Languages.
7. **Automated Tests**: Implement comprehensive backend unit, security, integration, and frontend tests.
8. **Completion Report**: Generate final completion report.

