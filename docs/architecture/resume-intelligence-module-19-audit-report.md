# Module 19 Existing-System Audit: Candidate Resume Intelligence UI & Profile Review Experience

- **Subsystem:** HirrApp Enterprise Resume Intelligence Subsystem
- **Module ID:** `MODULE_19_CANDIDATE_RESUME_INTELLIGENCE_UI`
- **Execution Date:** 2026-11-06
- **Auditor:** Principal Software Architect & QA Automation Engineer

---

## 1. Executive Summary

This audit assesses the readiness of HirrApp's codebase for **Module 19: Candidate Resume Intelligence UI & Profile Review Experience**.
The objective of Module 19 is to provide an authoritative, transparent, accessible, and responsive candidate experience where job seekers can view their uploaded resumes, monitor real-time processing status, inspect deep structured extractions (contact, career timelines, education, certifications, projects, languages, and canonical skills), review quality/completeness diagnostics, execute staged corrections and approvals, and confirm safe profile enrichment.

All foundation Modules 01 through 18 have been inspected and confirmed operational. No redundant resume parsers, matching engines, or authentication flows will be introduced.

---

## 2. Inventory of Reusable Existing Components (Modules 01–18)

| Module | Component / Contract | Existing Interface / Entity | Status | Role in Module 19 |
| :--- | :--- | :--- | :--- | :--- |
| **Mod 01** | Architecture Baseline | `ResumeIntelligenceReadinessService` | Verified | Administrative diagnostic model and capability verification. |
| **Mod 02** | Ingestion & Storage | `CandidateResumeService`, `UserDocument` | Verified | Candidate resume document retrieval, file metadata, MIME verification. |
| **Mod 03** | Text Extraction | `DocumentTextExtractionService` | Verified | Normalized text extraction and OCR diagnostics. |
| **Mod 04** | Parsing Persistence | `ResumeVersionService`, `ResumeVersion` | Verified | Version history and immutable parsing snapshots. |
| **Mod 05** | Format Compatibility | `ResumeFormatCompatibilityService` | Verified | Layout adaptation results and reading order recovery. |
| **Mod 06** | Section Recognition | `ResumeSectionRecognitionService` | Verified | FSM recognized document sections and bounding line indices. |
| **Mod 07** | Contact Extraction | `ResumeContactExtractionService` | Verified | Verified email, phone, location, LinkedIn/GitHub links. |
| **Mod 08** | Experience Extraction| `ResumeExperienceExtractionService` | Verified | Employer, title, dates, current employment, achievements. |
| **Mod 09** | Qualifications | `ResumeQualificationsExtractionService` | Verified | Education, certifications, projects, languages. |
| **Mod 10** | Canonical Skills | `ResumeSkillCanonicalizationService` | Verified | Standardized taxonomy match, match methods, aliases. |
| **Mod 11** | Timeline & Duration | `ResumeEmploymentTimelineService` | Verified | Overlap detection, distinct aggregate tenure, career gaps. |
| **Mod 12** | Quality Assessment | `ResumeQualityAssessmentService` | Verified | Overall quality score, completeness percentage, warnings. |
| **Mod 13** | Provenance & Evidence | `ResumeExtractionProvenanceService` | Verified | Source line locations, confidence scoring, evidence text. |
| **Mod 14** | Async Orchestration | `ResumeProcessingJobService` | Verified | Job state machine (`QUEUED`, `PROCESSING`, `COMPLETED`, `FAILED`), stages, attempts, retry. |
| **Mod 15** | Review & Staging | `ResumeExtractionStagingService` | Verified | Extraction staging entity, candidate draft editing, optimistic locking, approvals. |
| **Mod 16** | Profile Enrichment | `CandidateProfileEnrichmentService` | Verified | Auto-enrichment, conflict resolution, field-level audit trail. |
| **Mod 17** | Subscription Quotas | `ResumeParsingQuotaService` | Verified | Quota entitlements, allocations, consumption, reservation. |
| **Mod 18** | Explainable Matching | `ExplainableMatchScoringService` | Verified | 7-factor deterministic score, requirement breakdown, provisional check. |

---

## 3. Workflow State Mapping

The actual workflow extracted from Modules 14, 15, and 16 is:
1. **Document Upload:** Document ingested (`UserDocument`, scan status verified).
2. **Asynchronous Orchestration (Module 14):**
   - `QUEUED`: Job created, awaiting execution thread.
   - `PROCESSING`: Executing pipeline stages (`TEXT_EXTRACTION`, `SECTION_RECOGNITION`, `CONTACT_EXTRACTION`, `EXPERIENCE_EXTRACTION`, `QUALIFICATIONS_EXTRACTION`, `SKILL_CANONICALIZATION`, `TIMELINE_ANALYSIS`, `QUALITY_ASSESSMENT`, `PROVENANCE_TRACKING`).
   - `COMPLETED`: All extraction stages successfully executed.
   - `FAILED`: Unrecoverable error in a non-optional stage; eligible for retry if attempt count < max attempts.
3. **Extraction Staging & Review (Module 15):**
   - `PENDING_REVIEW`: Structured extraction ready for candidate inspection.
   - `IN_REVIEW`: Candidate is actively reviewing/editing staged draft.
   - `SUBMITTED`: Review submitted for validation.
   - `APPROVED`: Candidate approved staged values; triggers profile publication.
4. **Profile Auto-Enrichment (Module 16):**
   - `APPLIED`: Approved values merged with candidate profile.
   - `CONFLICT_DETECTED`: Conflicting profile values require explicit candidate decision.

---

## 4. Frontend Integration Assessment

- **Candidate Sidebar Navigation:** `frontend/app/user/layout/sidebar/sidebar.js` contains user navigation (`MY CAREER`). We will add the `Resume Intelligence` link (`/app/user/resume-intelligence/resume-intelligence.html`) with icon and badge.
- **Dedicated Feature Folder:** Follows standard 4-file pattern in `frontend/app/user/resume-intelligence/`:
  - `resume-intelligence.html`
  - `resume-intelligence.css`
  - `resume-intelligence.js`
  - `resume-intelligence.api.js`
- **Candidate Profile Link:** Add a direct navigation card/button in `frontend/app/user/profile/profile.html` directing candidates to "Manage Resume Intelligence & Approvals".

---

## 5. Security & Authorization Analysis

1. **Broken Object-Level Authorization (BOLA):** Every resume retrieval, review update, retry, or approval must verify that `document.user.id == authenticatedPrincipal.id`.
2. **Mass-Assignment Defense:** Review corrections must validate editable fields against strict DTOs. System fields (`candidateId`, `status`, `confidenceScore`) are immutable from client requests.
3. **Optimistic Locking:** Staging draft saves enforce revision checks (`revision` integer) to prevent concurrent overwrite.
4. **XSS Protection:** Extracted strings from resumes must be strictly sanitized and rendered via safe DOM methods (`textContent` or sanitized templates).

---

## 6. Implementation Action Plan

1. **Backend Service & Controller:**
   - Create `CandidateResumeIntelligenceService` and `CandidateResumeIntelligenceServiceImpl` to aggregate resume intelligence, processing state, quality assessment, structured sections, staging review, and profile enrichment.
   - Create `CandidateResumeIntelligenceController` at `/api/v1/candidates/me/resume-intelligence`.
2. **Frontend UI Implementation:**
   - Create `frontend/app/user/resume-intelligence/` (HTML, CSS, JS, API).
   - Integrate into candidate sidebar and profile views.
3. **Testing:**
   - Unit tests for backend service and controller.
   - Frontend automated tests (`resume-intelligence.test.mjs`).
   - Cumulative regression across Modules 14–19.

