# Resume Intelligence Architecture — Module 07 Completion Report
## Candidate Contact & Personal Information Extraction Engine

**Document Version:** 1.0.0  
**Status:** Completed & Verified  
**Module Name:** Module 07 — Candidate Contact & Personal Information Extraction  
**Date:** November 6, 2026  
**Audience:** Principal Software Architects, Senior Backend Engineers, Security Engineering, Enterprise QA

---

### 1. Executive Summary

Module 07 of HirrApp's Enterprise Resume Intelligence & Profile Enrichment platform implements a production-grade, 100% deterministic candidate contact and personal information extraction engine. 

Operating under the strict **Zero-AI architectural mandate**, the engine performs section-aware, multi-strategy text extraction using RFC email syntax validation, ITU-T E.164 phone normalization, comprehensive false-positive filtering, geographic lexicon parsing (city, state, country, postal code), and zero-outbound-network URL classification (preventing SSRF).

The extracted contact profile is persisted in the PostgreSQL `resume_contact_extractions` table and synchronizes automatically with downstream `resume_parsing_results`. The candidate-facing UI in `frontend/app/user/resume-upload/` strictly obeys the **4-file feature directory rule**, rendering real-time contact extraction badges, KPI chips, and an interactive contact review card with zero external runtime dependencies.

All changes have been verified with **100% passing automated tests**: 22 backend tests across unit and security suites, 101 cumulative backend regression tests spanning Modules 01–07, and 77 frontend tests across 28 suites.

---

### 2. Architecture & Design Principles

```
+-----------------------------------------------------------------------------------------------------+
|                                          RESUME INPUT                                               |
|                    (Module 05 Layout Adaptation & Module 06 Section Recognition)                    |
+-----------------------------------------------------------------------------------------------------+
                                                   │
                                                   ▼
+-----------------------------------------------------------------------------------------------------+
|                               RESUME CONTACT EXTRACTION ENGINE                                      |
|                                                                                                     |
|  [Priority A: CONTACT / PREAMBLE Sections]   ───►   [Priority B: Document Header Lines (Top 15)]   |
|                                                                                                     |
|  ┌─────────────────────────┐  ┌─────────────────────────┐  ┌─────────────────────────────────────┐  |
|  │  CandidateNameExtractor │  │     EmailExtractor      │  │           PhoneExtractor            │  |
|  │  - Exclude Job Titles   │  │  - RFC Syntax Validation│  │  - International Prefix Detection   │  |
|  │  - Exclude Companies    │  │  - Trailing Punctuation │  │  - E.164 Normalization (+1, +91)    │  |
|  │  - Exclude Degrees      │  │  - Deduplication        │  │  - Strip Extension (x1234)         │  |
|  │  - Title-Case All-Caps  │  │  - Strict Mailbox/Domain│  │  - Filter Years, Dates, Zip Codes   │  |
|  └─────────────────────────┘  └─────────────────────────┘  └─────────────────────────────────────┘  |
|  ┌─────────────────────────┐  ┌─────────────────────────┐                                           |
|  │    LocationExtractor    │  │ ProfessionalUrlExtractor│                                           |
|  │  - US States & Can/Ind  │  │  - LinkedIn / GitHub    │                                           |
|  │  - Zip, PIN, Postal     │  │  - Portfolio Showcases  │                                           |
|  │  - Formatted Location   │  │  - Personal Website     │                                           |
|  │  - No External Geocoding│  │  - Zero SSRF / No Fetch │                                           |
|  └─────────────────────────┘  └─────────────────────────┘                                           |
+-----------------------------------------------------------------------------------------------------+
                                                   │
                                                   ▼
+-----------------------------------------------------------------------------------------------------+
|                                       PERSISTENCE & SYNC                                            |
|                                                                                                     |
|  1. Persist to resume_contact_extractions (Full contact profile + evidence audit trail)              |
|  2. Synchronize to resume_parsing_results (Downstream consumer compatibility contract)               |
|  3. Fail-Closed Security Policy (INFECTED, QUARANTINED, SCAN_FAILED rejected with 403 Forbidden)     |
|  4. Strict IDOR Authorization (User ownership verified against UserDocument & ResumeVersion)         |
+-----------------------------------------------------------------------------------------------------+
```

#### Key Architectural Highlights
1. **Zero-AI & Deterministic Execution:** Zero LLMs, probabilistic parsers, or third-party cognitive cloud services. All extractions are 100% repeatable, rule-based, and auditable.
2. **Strict SSRF Prevention:** Extracted URLs are parsed lexically and classified into `LINKEDIN`, `GITHUB`, `PORTFOLIO`, `WEBSITE`, and `OTHER_LINK`. Under no circumstance does the backend initiate outbound HTTP/DNS requests to inspect or validate target URLs.
3. **Candidate Profile Isolation:** Module 07 extracts and preserves resume-specific contact attributes. It deliberately does **not** mutate the candidate's core `UserProfile` or identity records directly; profile enrichment and reconciliation are strictly delegated to Module 16.
4. **Section-Aware Prioritization:** The engine prioritizes text from Module 06's recognized `CONTACT` and `PREAMBLE` sections, falling back to top header lines. This guarantees that company phone numbers, corporate support emails, or client references in the resume body do not supersede the candidate's primary contact details.
5. **Auditable Evidence Model:** Each extracted attribute captures its raw value, normalized value, source section, start line, end line, deterministic rule ID, confidence rating, and ambiguity flags.

---

### 3. Database Schema Implementation

#### Migration Script: `V150_1__resume_intelligence_contact_extraction.sql`
Appended with `^^^` delimiter into `src/main/resources/schema.sql` and manual migration scripts:

```sql
CREATE TABLE IF NOT EXISTS resume_contact_extractions (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL REFERENCES resume_versions(id) ON DELETE CASCADE,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    full_name VARCHAR(150),
    first_name VARCHAR(100),
    last_name VARCHAR(100),
    primary_email VARCHAR(255),
    additional_emails TEXT,
    primary_phone VARCHAR(50),
    phone_country_code VARCHAR(10),
    additional_phones TEXT,
    city VARCHAR(100),
    state_or_region VARCHAR(100),
    country VARCHAR(100),
    postal_code VARCHAR(30),
    formatted_location VARCHAR(255),
    linkedin_url VARCHAR(500),
    github_url VARCHAR(500),
    portfolio_url VARCHAR(500),
    website_url VARCHAR(500),
    additional_links TEXT,
    status VARCHAR(50) NOT NULL,
    fields_extracted_count INT NOT NULL DEFAULT 0,
    missing_fields VARCHAR(500),
    ambiguous_fields VARCHAR(500),
    evidence_json TEXT,
    warnings TEXT,
    duration_ms BIGINT DEFAULT 0,
    extracted_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_resume_contact_version UNIQUE (resume_version_id)
);

CREATE INDEX IF NOT EXISTS idx_resume_contact_candidate ON resume_contact_extractions(candidate_id);
CREATE INDEX IF NOT EXISTS idx_resume_contact_document ON resume_contact_extractions(document_id);
CREATE INDEX IF NOT EXISTS idx_resume_contact_email ON resume_contact_extractions(primary_email);
CREATE INDEX IF NOT EXISTS idx_resume_contact_phone ON resume_contact_extractions(primary_phone);
```

---

### 4. Backend Components & REST APIs

#### Packages Created under `com.hyrrapp.modules.resumeintelligence.contact.*`:
- **`enums`**:
  - `ContactFieldType`: Identifies 15 discrete contact elements (`NAME`, `FIRST_NAME`, `LAST_NAME`, `EMAIL`, `PHONE`, `LOCATION`, `CITY`, `STATE`, `COUNTRY`, `POSTAL_CODE`, `LINKEDIN`, `GITHUB`, `PORTFOLIO`, `WEBSITE`, `OTHER_LINK`).
  - `ContactFieldStatus`: Field quality categorization (`EXTRACTED`, `AMBIGUOUS`, `INVALID`, `NOT_FOUND`, `REQUIRES_REVIEW`).
  - `ContactExtractionStatus`: Profile-level extraction outcome (`COMPLETED`, `COMPLETED_WITH_WARNINGS`, `PARTIALLY_EXTRACTED`, `AMBIGUOUS`, `NOT_FOUND`, `FAILED`).
- **`model` & `dto`**:
  - `ExtractedContactField`: Granular evidence tracking with rule ID and confidence score.
  - `ExtractedContactProfile`: Aggregate extraction object.
  - `ExtractedContactFieldDto` & `ExtractedContactProfileDto`: REST responses.
- **`engine`**:
  - `CandidateNameExtractor`: Heuristic name identification with lexical exclusion of >30 common job titles, degrees, and institutions, title-casing normalization, and culture-aware matching (hyphenated, apostrophes, initials, suffixes).
  - `EmailExtractor`: RFC regex parsing, trailing punctuation trimming, lowercase normalization, deduplication.
  - `PhoneExtractor`: International calling code detection, E.164 normalization, extension parsing, and strict elimination of 4-digit year spans, dates, and postal codes.
  - `LocationExtractor`: Rule-based parsing of cities, US/Canada/India states, postal codes, and countries without external geocoding.
  - `ProfessionalUrlExtractor`: Categorization of LinkedIn, GitHub, portfolio hosts, and personal websites with https scheme normalization and zero external requests.
  - `ResumeContactExtractionEngineImpl`: Section-aware coordinator orchestrating extractors across priority regions.
- **`entity` & `repository`**:
  - `ResumeContactExtractionEntity`: JPA entity mapping to `resume_contact_extractions`.
  - `ResumeContactExtractionRepository`: Spring Data JPA repository.
- **`service`**:
  - `ResumeContactExtractionService` & `ResumeContactExtractionServiceImpl`: Security enforcement, version resolution, extraction orchestration, database persistence, and parsing result synchronization.

#### REST Endpoints in `CandidateResumeController.java`:
1. `GET /api/v1/candidates/me/resumes/{id}/contact`: Retrieve latest contact extraction for the candidate's resume document.
2. `GET /api/v1/candidates/me/resumes/{id}/versions/{versionNumber}/contact`: Retrieve contact extraction for a specific historical version.
3. `POST /api/v1/candidates/me/resumes/{id}/extract-contact`: Trigger on-demand deterministic contact extraction and persistence.

---

### 5. Frontend UI Implementation (Strict 4-File Rule)

All user-facing capabilities were added to the existing four files under `frontend/app/user/resume-upload/`:
1. `resume-upload.api.js`: Added `getResumeContact`, `getResumeVersionContact`, and `extractResumeContact` methods.
2. `resume-upload.html`:
   - Added `Contact Info` KPI chip in the document header.
   - Added `Extracted Contact Info` navigation tab and tab button.
   - Added `#ru-contact-box` container with manual extraction trigger (`#ru-extract-contact-btn`) and contact card layout.
3. `resume-upload.css`: Responsive grid layout, identity banner, contact channel pills, professional link badges, and status indicators.
4. `resume-upload.js`:
   - State management for `currentContactData`.
   - Dynamic tab switching between Text, Versions, Layout, Sections, and Contact.
   - Robust rendering with HTML escaping to prevent XSS.
   - Integration of `contactStatus` badges in the version history table.

---

### 6. Automated Test Verification & Quality Evidence

#### 1. Frontend Test Suite
- **Command:** `node --test frontend/tests/resume-*.test.mjs`
- **Result:** **77 passed, 0 failed, 28 suites, 100% passing**.
- Covers API client contracts, HTML sanitization, empty state rendering, field card binding, and version history badge mapping.

#### 2. Module 07 Backend Test Suites
- **Classes Executed:**
  - `ResumeContactExtractionEngineTest` (11 tests)
  - `ResumeContactExtractionSecurityTest` (11 tests)
- **Result:** **22 passed, 0 failed, 0 errors, 100% passing**.
- Validated:
  - Complete contact profile extraction
  - Cultural name conventions (apostrophes, hyphens, middle initials, suffixes, ALL_CAPS title casing)
  - Rejection of job titles, companies, and headers as names
  - Email syntax validation, trailing punctuation stripping, and deduplication
  - Phone extraction with E.164 normalization, international calling codes, and extensions
  - Phone false-positive filtering (year ranges, dates, zip codes, IP addresses)
  - Geographic location parsing (US states, Canada, India, postal codes)
  - URL classification with https normalization and SSRF prevention
  - Section-aware prioritization (Module 06 `CONTACT`/`PREAMBLE` over body)
  - Deterministic repeatability
  - Authentication rejection (`AccessDeniedException`)
  - Cross-candidate IDOR prevention
  - Fail-closed security blocking on `INFECTED`, `QUARANTINED`, and `SCAN_FAILED` resumes
  - Inactive/deleted document rejection (`BadRequestException`)
  - Caching and parsing result synchronization

#### 3. Cumulative Regression Test Suite (Modules 01 through 07)
- **Command:** `.\mvnw.cmd test "-Dtest=ResumeIntelligenceReadinessServiceTest,ResumeIntelligenceAdminControllerTest,DocumentFormatExtractorTest,TextNormalizerTest,DocumentTextExtractionSecurityTest,ResumeVersionDomainAndPersistenceTest,ResumeVersionSecurityAndServiceTest,ResumeLayoutAdaptationEngineTest,ResumeFormatCompatibilitySecurityTest,ResumeSectionFsmEngineTest,ResumeSectionRecognitionSecurityTest,ResumeContactExtractionEngineTest,ResumeContactExtractionSecurityTest"`
- **Result:** **101 tests run, 0 failures, 0 errors, 0 skipped, 100% passing**.

---

### 7. Module Roadmap Status & Next Steps

| Module | Name | Status |
|---|---|---|
| Module 01 | Resume Intelligence Architecture & Existing-System Integration | **COMPLETED** |
| Module 02 | Secure Resume Document Ingestion & Validation | **COMPLETED** |
| Module 03 | Document Text Extraction & Normalization Engine | **COMPLETED** |
| Module 04 | Resume Parsing Domain Model, Persistence & Versioning | **COMPLETED** |
| Module 05 | Resume Format Compatibility & Layout Adaptation Engine | **COMPLETED** |
| Module 06 | Finite-State-Machine Resume Section Recognition | **COMPLETED** |
| **Module 07** | **Candidate Contact & Personal Information Extraction** | **COMPLETED** |
| Module 08 | Work Experience & Employment History Extraction | **READY TO COMMENCE** |

Module 07 is fully verified, architecturally compliant, and ready for production deployment. The foundation is set for Module 08 (Work Experience & Employment History Extraction).

