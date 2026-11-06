# Module 04: Resume Parsing Domain Model, Persistence & Versioning — Completion Report

**Application:** HirrApp Enterprise Resume Intelligence & Profile Enrichment  
**Module:** Module 04 — Resume Parsing Domain Model, Persistence & Versioning  
**Status:** COMPLETE & VERIFIED  
**Date:** November 2026  
**Security & Architecture Rule:** Deterministic processing; ZERO AI / LLM / external generative APIs.

---

## 1. Executive Summary

Module 04 establishes the enterprise domain model, persistence architecture, and immutable versioning mechanism for HirrApp's Resume Intelligence & Profile Enrichment platform. Building directly on Module 01 (Architecture & System Integration), Module 02 (Secure Resume Ingestion & Validation), and Module 03 (Document Text Extraction & Normalization Engine), Module 04 provides a rock-solid, version-aware foundation that separates:
1. **Original uploaded files** (`UserDocument` in `user_documents`)
2. **Immutable version revisions & lineage** (`ResumeVersion` in `resume_versions`)
3. **Persisted normalized extraction results** (`ResumeExtractionResultEntity` in `resume_extraction_results`)
4. **Structured parsing result contracts** (`ResumeParsingResultEntity` in `resume_parsing_results`)
5. **Governance and audit trail records** (`ResumeVersionAuditEntity` in `resume_version_audits`)

The implementation strictly satisfies the **zero-AI constraint**, executing 100% deterministically via Java 21, Spring Boot, Spring Data JPA, and PostgreSQL.

---

## 2. Architecture & Domain Model

```
Candidate Profile (users)
       │ 1
       │
       ▼ *
UserDocument (user_documents) ─── [Physical storage, mime, size, raw file checksum]
       │ 1
       │
       ▼ *
ResumeVersion (resume_versions) ─── [Immutable revision, root_document_id, version_number, is_current, @Version]
       │
       ├─── 1:1 ──► ResumeExtractionResultEntity (resume_extraction_results) [Module 03 normalized text, pages, words]
       │
       ├─── 1:1 ──► ResumeParsingResultEntity (resume_parsing_results) [Modules 06–12 structured parsing contract]
       │
       └─── 1:* ──► ResumeVersionAuditEntity (resume_version_audits) [Version creation, replacements, duplicates]
```

### 2.1 Domain Responsibilities
- **`ResumeVersion` (`com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion`)**:
  - Encapsulates a distinct revision of a resume.
  - Linked to `candidate_id` and the underlying `document_id`.
  - Tracks `root_document_id` to maintain sequence lineage (`v1`, `v2`, `v3`).
  - Enforces `is_current` flag (atomically updated so only the active replacement is current).
  - Employs `@Version private Long optLockVersion` for optimistic concurrency protection against race conditions.
  - Records `provenance_type` (`INITIAL_UPLOAD`, `REPLACEMENT_UPLOAD`, `VERSION_UPLOAD`, `REPROCESSED`).
  - Enforces database constraint: `UNIQUE (root_document_id, version_number)`.

- **`ResumeExtractionResultEntity` (`com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeExtractionResultEntity`)**:
  - 1-to-1 association with a specific `ResumeVersion`.
  - Persists extraction status (`COMPLETED`, `REQUIRES_OCR`, etc.), engine identifier (`Apache PDFBox 3.0.5`, `Apache POI-OOXML 5.2.5`), character counts, word counts, line counts, and normalized text.
  - Guarantees that each version retains its own immutable extraction output without risk of cross-version contamination.

- **`ResumeParsingResultEntity` (`com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeParsingResultEntity`)**:
  - Structured parsing boundary for downstream modules (Modules 06–12).
  - Accommodates parser version (`1.0.0`), schema version (`v1`), parsing status (`PENDING`, `PARSED`, `FAILED`), structured payload, detected sections, and confidence scores.
  - Provides a clean fallback `PENDING` contract prior to execution of downstream intelligence modules.

- **`ResumeVersionAuditEntity` (`com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersionAuditEntity`)**:
  - Immutable audit history capturing version creation, replacement, duplicate detection, and result associations.
  - Never stores raw resume text or sensitive tokens.

---

## 3. Database Persistence & Migrations

### 3.1 Migration Artifacts
- **Migration Script**: `src/main/resources/db/manual/V147_1__resume_intelligence_parsing_domain_and_versioning.sql`
- **Cumulative Schema**: Appended to `src/main/resources/schema.sql` utilizing the project's canonical `^^^` statement separator.

### 3.2 Tables Created
| Table Name | Primary Purpose | Key Constraints |
|---|---|---|
| `resume_versions` | Immutable version metadata & lineage | `FK -> users(id)`, `FK -> user_documents(id)`, `UNIQUE(root_document_id, version_number)` |
| `resume_extraction_results` | Persisted Module 03 normalized text | `FK -> resume_versions(id)`, `FK -> user_documents(id)`, `UNIQUE(resume_version_id)` |
| `resume_parsing_results` | Downstream parsing boundary payload | `FK -> resume_versions(id)`, `UNIQUE(resume_version_id)` |
| `resume_version_audits` | Version governance & audit log | `FK -> users(id)` |

---

## 4. Version Management & Duplicate Upload Policy

### 4.1 Immutability & Replacement
- When an initial resume is uploaded via `POST /api/v1/candidates/me/resumes`, version 1 is created with `is_current = true`.
- When an authorized replacement is uploaded via `POST /api/v1/candidates/me/resumes/{id}/replace` or `.../version`:
  - An atomic check detects identical content using cryptographic SHA-256 content hashes.
  - If duplicate: records `AuditAction.DUPLICATE_DETECTED` and returns the existing active version without creating redundant database records.
  - If new: unsets `is_current` on previous versions for that root document, creates the next version (`vN+1`), links `parent_version_id`, sets `is_current = true`, and emits `candidate.resume.version_created` via the transactional outbox.

### 4.2 Concurrency & Race Condition Defense
- Database-level unique constraint on `(root_document_id, version_number)` guarantees no two concurrent threads can assign the same version number.
- `@Version` optimistic locking on `ResumeVersion` guards against conflicting state mutations.

---

## 5. REST API Endpoints

Integrated into `com.hyrrapp.modules.candidate.controller.CandidateResumeController`:

| Method | Endpoint | Description | Status Code |
|---|---|---|---|
| `GET` | `/api/v1/candidates/me/resumes/{id}/versions` | List chronological version history for resume | `200 OK` |
| `GET` | `/api/v1/candidates/me/resumes/{id}/versions/{versionNumber}` | Retrieve specific version metadata | `200 OK` |
| `GET` | `/api/v1/candidates/me/resumes/{id}/versions/{versionNumber}/extraction` | Retrieve extraction result for specific version | `200 OK` |
| `GET` | `/api/v1/candidates/me/resumes/{id}/versions/{versionNumber}/parsing-result` | Retrieve structured parsing contract for version | `200 OK` |
| `POST` | `/api/v1/candidates/me/resumes/{id}/replace` | Upload replacement resume file & create next version | `201 CREATED` / `200 OK (duplicate)` |
| `GET` | `/api/v1/candidates/me/resumes/{id}/audits` | Retrieve version audit trail | `200 OK` |

---

## 6. Frontend Integration

Maintained strictly within the 4-file feature directory: `frontend/app/user/resume-upload/`:
1. `resume-upload.html`:
   - Added `📜 History` button in the resumes table.
   - Added `#ru-versions-modal` modal displaying full version lineage, status badges, chips, and replacement triggers.
2. `resume-upload.css`:
   - Added responsive timeline styling (`.ru-versions-timeline`), `.ru-version-card`, `.ru-badge-current`, `.ru-badge-historical`, and chips.
3. `resume-upload.api.js`:
   - Added `getResumeVersions`, `getResumeVersion`, `getResumeVersionParsing`, `replaceResume`, and `getResumeVersionAudits`.
4. `resume-upload.js`:
   - Added `openVersionsModal`, `renderVersionsList`, `viewVersionParsingResult`, and event bindings for version inspection and replacement uploads.

---

## 7. Verification Evidence & Test Summary

### 7.1 Backend Automated Tests (86 Passing Tests)
- `ResumeVersionDomainAndPersistenceTest`:
  - `testCreateInitialVersion`: Verifies initial v1 creation, root document linkage, and audit logging.
  - `testCreateNextReplacementVersion`: Verifies v2 creation, unsetting `is_current` on v1, and parent version lineage.
  - `testAssociateExtractionResult`: Verifies extraction result persistence, normalized text preservation, and status updates.
  - `testAssociateParsingResult`: Verifies structured parsing persistence and status updates.
  - `testRecordDuplicateUpload`: Verifies duplicate hash audit recording without spurious version creation.
- `ResumeVersionSecurityAndServiceTest`:
  - `testDenyCrossCandidateVersionAccess`: Verifies IDOR protection (throws `AccessDeniedException` if candidate does not own document).
  - `testDenyUnauthenticatedAccess`: Rejects requests without authenticated principal.
  - `testNonExistentResumeThrowsNotFound`: Verifies `ResourceNotFoundException`.
  - `testDefaultPendingParsingResultContract`: Confirms `PENDING` contract boundary when unparsed.
  - `testDuplicateReplacementReturnsExistingVersion`: Confirms duplicate detection returns existing version with informative message.
- Regression suites: `TextNormalizerTest` (11), `DocumentFormatExtractorTest` (9), `DocumentTextExtractionSecurityTest` (5), `Module47DocumentStorageAndResumeSecurityTest` (45), `ResumeIntelligenceReadinessServiceTest` (6), `ResumeIntelligenceAdminControllerTest` (7).

### 7.2 Frontend Automated Tests (50 Passing Tests)
- `frontend/tests/resume-version-management.test.mjs`:
  - 5 tests verifying API clients for version history, specific version lookup, parsing results, audits, and 404 error handling.
  - 2 tests verifying controller DOM rendering of version cards, distinguishing active current from archived versions.
- Combined frontend test suites (Module 01, 02, 03, 04): **50 passing tests**, 0 failures.

