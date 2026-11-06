# Module 07: Candidate Contact & Personal Information Extraction — Repository Audit Report

**Application:** HirrApp Enterprise Resume Intelligence & Profile Enrichment  
**Module:** Module 07 — Candidate Contact & Personal Information Extraction  
**Date:** November 2026  
**Status:** Audit Completed; Ready for Implementation  
**Constraint Mandate:** 100% Deterministic rule-based extraction; ZERO AI / LLM / external generative APIs.

---

## 1. Executive Summary

Module 07 introduces the **Candidate Contact & Personal Information Extraction Engine** to the HirrApp platform. This module sits directly downstream of:
- **Module 03:** Document Text Extraction & Normalization
- **Module 04:** Resume Parsing Domain Model, Persistence & Versioning
- **Module 05:** Resume Format Compatibility & Layout Adaptation
- **Module 06:** Finite-State-Machine Resume Section Recognition

The objective of Module 07 is to deterministically parse and extract structured contact and personal identity details from candidate resumes:
- Candidate full name (first, last, middle/additional names, titles/suffixes handled cleanly)
- Email addresses (primary and additional, with syntax validation and deduplication)
- Phone numbers (international E.164, country calling codes, domestic formats, extensions)
- Location information (city, state/region, country, postal codes)
- Professional URLs (LinkedIn, GitHub, Portfolio, personal website, other professional profiles)
- Extraction quality, evidence tracking, ambiguous flags, and missing field diagnostics.

---

## 2. Repository Component Inventory & Audit Findings

| Component / Subsystem | Current Status in Repository | Reusability & Integration Plan for Module 07 |
|---|---|---|
| `UserDocument` & `UserDocumentRepository` | Implemented (Module 02) | Reusable. Supplies document metadata, malware scan status (`CLEAN`, `INFECTED`, `QUARANTINED`), and ownership. |
| `ResumeVersion` & `ResumeVersionRepository` | Implemented (Module 04) | Reusable. Every contact extraction must be strictly bound to a specific `resume_version_id` to ensure version isolation. |
| `ResumeParsingResultEntity` | Implemented (Module 04) | Reusable. Downstream parsing contract syncs overall parsing status and `structuredPayload`. |
| `ResumeFormatCompatibilityService` | Implemented (Module 05) | Reusable. Provides linearized, normalized text free of multi-column interleaving and header/footer debris. |
| `ResumeSectionRecognitionService` & `SectionRecognitionResult` | Implemented (Module 06) | Reusable. Supplies segmented `CONTACT` and `PREAMBLE` sections, providing high-precision search regions for name and contact info before scanning general document text. |
| `UserProfile` (`com.hyrrapp.modules.user.entity.UserProfile`) | Implemented | Reusable reference. Contains existing candidate contact attributes: `firstName`, `lastName`, `phone`, `city`, `state`, `country`, `address`, `websiteUrl`. Note: Module 07 does NOT overwrite `UserProfile` directly (profile auto-enrichment and conflict resolution belong strictly to Module 16). |
| Contact Extraction Domain Model & Persistence | Missing | Must be implemented: `ResumeContactExtractionEntity`, `ResumeContactExtractionRepository`, database migration `V150_1__resume_intelligence_contact_extraction.sql`. |
| Deterministic Contact Extraction Engine | Missing | Must be implemented: `ResumeContactExtractionEngine` & `ResumeContactExtractionEngineImpl` with dedicated deterministic parsers for name, email, phone, location, and URLs. |
| Contact Extraction Service | Missing | Must be implemented: `ResumeContactExtractionService` & `ResumeContactExtractionServiceImpl` handling fail-closed malware checks, IDOR validation, layout & section retrieval, FSM contact extraction, persistence, and parsing contract sync. |
| Candidate REST Endpoints | Partially implemented | Must be extended in `CandidateResumeController`: `GET /api/v1/candidates/me/resumes/{id}/contact`, `GET /api/v1/candidates/me/resumes/{id}/versions/{versionNumber}/contact`, `POST /api/v1/candidates/me/resumes/{id}/extract-contact`. |
| Frontend Candidate Interface (`frontend/app/user/resume-upload/`) | Implemented (Modules 02–06) | Strictly preserve 4-file structure: extend `resume-upload.html`, `resume-upload.css`, `resume-upload.api.js`, `resume-upload.js` to render extracted contact cards, status badges, missing/ambiguous warnings, and manual extraction triggers. |

---

## 3. Strict Scope & Module Boundaries

### In Scope for Module 07:
1. Deterministic candidate name extraction from contact section, preamble, and header lines with false-positive filtering (rejecting job titles, universities, headings).
2. Deterministic email extraction with RFC-compliant regex, trailing punctuation cleanup, deduplication, and primary vs. additional categorization.
3. Deterministic phone number extraction supporting international dialing codes (`+1`, `+91`, `+44`, etc.), domestic patterns, separators (dashes, dots, spaces, parens), and extension extraction without mistaking years or postal codes for phone numbers.
4. Deterministic location parsing for city, state/region, country, and postal code from contact lines.
5. Deterministic URL extraction and domain classification for LinkedIn (`linkedin.com/in/...`), GitHub (`github.com/...`), portfolio sites, and general websites.
6. Minimal extraction evidence tracking: field type, raw value, normalized value, source section, rule ID, and validation/ambiguity status.
7. Database persistence in `resume_contact_extractions` table and sync to `resume_parsing_results`.
8. Complete candidate UI integration in `resume-upload`.
9. Unit, integration, security, and frontend test suites.

### Out of Scope (Modules 08–25):
- Module 08: Employment history, job titles, companies, employment dates.
- Module 09: Education degrees, universities, certifications, academic projects.
- Module 10: Enterprise skills taxonomy and canonicalization.
- Module 13: Full evidence provenance graph and confidence scoring framework.
- Module 16: Automated candidate profile enrichment, data overwrite, and conflict resolution.
- External network requests / SSRF: Zero outbound HTTP calls to extracted candidate URLs or third-party enrichment APIs.

---

## 4. Implementation Plan & Execution Sequence

1. **Database Migration:** Create `src/main/resources/db/manual/V150_1__resume_intelligence_contact_extraction.sql` and append `resume_contact_extractions` table to `src/main/resources/schema.sql` with delimiter `^^^`.
2. **Domain Model & DTOs:** Create in `com.hyrrapp.modules.resumeintelligence.contact`:
   - `ContactFieldType`: `NAME`, `EMAIL`, `PHONE`, `LOCATION`, `LINKEDIN`, `GITHUB`, `PORTFOLIO`, `WEBSITE`.
   - `ContactFieldStatus`: `EXTRACTED`, `AMBIGUOUS`, `INVALID`, `NOT_FOUND`, `REQUIRES_REVIEW`.
   - `ExtractedContactField`: Individual field record with evidence, raw text, normalized value, source section, and rule ID.
   - `ExtractedContactProfile`: Aggregate extraction domain model.
   - `ExtractedContactProfileDto` & `ExtractedContactFieldDto`.
   - `ResumeContactExtractionEntity` & `ResumeContactExtractionRepository`.
3. **Deterministic Extraction Engine:**
   - `CandidateNameExtractor`: Heuristic name identification using contact section lines, preamble text, dictionary exclusion (job titles, degrees, company names, cities), capitalization analysis, and comma/hyphen handling.
   - `EmailExtractor`: Robust regex `[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}` with trailing punctuation stripping and deduplication.
   - `PhoneExtractor`: International calling code recognition, numeric bounded length (7 to 15 digits), non-digit separator handling, and false-positive year/postal code exclusion.
   - `LocationExtractor`: City, state/region, country, and postal code extraction using recognized country/state patterns, comma separation, and postal code regex.
   - `ProfessionalUrlExtractor`: Domain matching for LinkedIn, GitHub, portfolio hosts, trailing punctuation stripping, and scheme normalization (`https://`).
   - `ResumeContactExtractionEngine` & `ResumeContactExtractionEngineImpl`: Coordinates field extractors across `CONTACT` and `PREAMBLE` sections, falling back to full document header lines if needed.
4. **Service & Controller Layer:**
   - `ResumeContactExtractionService` & `ResumeContactExtractionServiceImpl`: Enforces authentication, fail-closed malware verification, layout text & section retrieval, FSM extraction execution, persistence, and parsing result sync.
   - Expose endpoints in `CandidateResumeController`:
     - `GET /me/resumes/{id}/contact`
     - `GET /me/resumes/{id}/versions/{versionNumber}/contact`
     - `POST /me/resumes/{id}/extract-contact`
5. **Frontend Integration:**
   - Update `frontend/app/user/resume-upload/resume-upload.api.js`: Add `getResumeContact`, `getResumeVersionContact`, `extractResumeContact`.
   - Update `frontend/app/user/resume-upload/resume-upload.html`: Add "Contact & Personal Info" tab and `#ru-contact-box` container.
   - Update `frontend/app/user/resume-upload/resume-upload.css`: Add styles for contact cards, field badges, ambiguity warnings, and professional link pills.
   - Update `frontend/app/user/resume-upload/resume-upload.js`: Wire up contact data loading, view switching, contact profile rendering, and trigger button.
6. **Automated Testing & Verification:**
   - Unit tests: `ResumeContactExtractionEngineTest`.
   - Service & Security tests: `ResumeContactExtractionSecurityTest`.
   - Frontend tests: `frontend/tests/resume-contact-extraction.test.mjs`.
   - Full regression across Modules 01–07.
7. **Completion Documentation:** Generate `docs/architecture/resume-intelligence-module-07-completion-report.md`.

