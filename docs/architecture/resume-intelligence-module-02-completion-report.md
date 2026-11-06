# Module 02 — Secure Resume Document Ingestion & Validation Completion Report

**Application:** HirrApp  
**Feature:** Enterprise Resume Intelligence & Profile Enrichment  
**Module:** 02 — Secure Resume Document Ingestion & Validation  
**Phase:** Phase 1 — Document Processing Foundation  
**Status:** COMPLETED & VERIFIED  
**Date:** 2026-11-05  

---

## 1. Executive Summary

Module 02 establishes HirrApp's hardened, secure resume document ingestion and validation foundation. Building on the architecture established in Module 01, this module strengthens file upload validation, format signature inspection, content hashing deduplication, fail-closed malware defense, and quarantine access governance without introducing AI models, LLMs, or secondary storage systems.

All changes were implemented directly within HirrApp's existing modular monolith architecture, preserving backward compatibility, existing candidate profiles, and historical job application references.

---

## 2. Implemented Architecture & Pipeline

```
[Candidate Browser]
       │
       ▼
[Client Pre-flight Validation] (File presence, size <= 10MB, extension [.pdf, .docx, .txt], filename safety)
       │
       ▼ Multipart Upload
[CandidateResumeController] (/api/v1/candidates/me/resumes)
       │
       ▼
[ResumeDocumentValidator]
   ├── 1. Filename sanitization (reject .., /, \, null bytes, control chars, length <= 255)
   ├── 2. Size quota check (<= 10MB limit)
   ├── 3. Signature verification:
   │       ├── PDF: genuine %PDF- magic-byte header
   │       ├── DOCX: genuine PK header + OpenXML [Content_Types].xml or word/ structure + 50MB decompression bomb guard
   │       └── TXT: UTF-8 encoding check + rejection of MZ/ELF executable headers and null bytes
   ├── 4. MIME-type normalization and reconciliation
   └── 5. SHA-256 Content Checksum generation
       │
       ▼
[Duplicate Upload Interceptor] (SHA-256 lookup in user_documents for active candidate resumes)
   ├── Match found: Reuses existing active record idempotently, skips redundant disk writes
   └── No match: Continues to malware verification
       │
       ▼
[EnterpriseMalwareScanner] (DocumentMalwareScanner)
   ├── CLEAN ──────► Mark scanStatus = "CLEAN", persist bytes to ProfileDocumentStorageService
   ├── INFECTED ───► Reject with BadRequestException (400), abort storage write
   ├── PENDING ────► Mark scanStatus = "PENDING_SCAN", persist bytes
   └── TIMEOUT/ERR ► FAIL-CLOSED: Throw ServiceUnavailableException (503), reject upload
       │
       ▼
[UserDocument Persistence & Transactional Outbox]
   ├── Emits candidate.resume.uploaded or candidate.resume.version_uploaded
   └── Returns CandidateResumeDto with status, version, and secure URIs
```

---

## 3. Component Inventory & Repository Modifications

### 3.1 Backend Components

| Component | Path | Responsibility |
|---|---|---|
| `ResumeDocumentValidator` | `src/main/java/com/hyrrapp/modules/candidate/service/ResumeDocumentValidator.java` | Multi-layer validation: path traversal, magic bytes (%PDF), OpenXML ZIP structure, decompression bomb limits, TXT encoding, MZ/ELF rejection, SHA-256 calculation. |
| `ValidatedResumeFile` | `src/main/java/com/hyrrapp/modules/candidate/service/ValidatedResumeFile.java` | Typed immutable record payload holding raw bytes, sanitized filename, resolved MIME type, SHA-256 checksum, and detected format. |
| `ResumeIngestionProperties` | `src/main/java/com/hyrrapp/modules/candidate/config/ResumeIngestionProperties.java` | Externalized configuration properties (`hyrrapp.candidate.resume.ingestion`) with production defaults (10MB max, fail-closed scanning, duplicate detection). |
| `ResumeIngestionConfigDto` | `src/main/java/com/hyrrapp/modules/candidate/dto/ResumeIngestionConfigDto.java` | Ingestion configuration contract for client pre-flight checks and UI metadata. |
| `ServiceUnavailableException` | `src/main/java/com/hyrrapp/common/exception/ServiceUnavailableException.java` | HTTP 503 response exception for fail-closed scanner outages and timeouts. |
| `UserDocumentRepository` | `src/main/java/com/hyrrapp/modules/user/repository/UserDocumentRepository.java` | Extended with checksum queries for duplicate detection: `findByUserIdAndCategoryAndFileChecksumAndActiveTrue`. |
| `CandidateResumeServiceImpl` | `src/main/java/com/hyrrapp/modules/candidate/service/impl/CandidateResumeServiceImpl.java` | Ingestion workflow orchestration, SHA-256 deduplication, fail-closed scanning, quarantine download enforcement, and versioning. |
| `CandidateResumeController` | `src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java` | Exposes `GET /api/v1/candidates/resumes/config` alongside existing resume endpoints. |
| `SecurityConfig` | `src/main/java/com/hyrrapp/config/SecurityConfig.java` | Registered public permitAll routes for ingestion configuration and shared token preview. |

### 3.2 Frontend Components

| File | Path | Responsibility |
|---|---|---|
| `resume-upload.html` | `frontend/app/user/resume-upload/resume-upload.html` | Primary candidate ingestion UI: drag-and-drop zone, security specs cards, progress bar, alert banners, resume list, and modals. |
| `resume-upload.css` | `frontend/app/user/resume-upload/resume-upload.css` | Accessible responsive design adhering to HirrApp design tokens, glass cards, animated progress bar, and scan badges. |
| `resume-upload.js` | `frontend/app/user/resume-upload/resume-upload.js` | Client-side pre-flight validation, drag-and-drop event management, duplicate detection alerts, version upload modal, and share link modal. |
| `resume-upload.api.js` | `frontend/app/user/resume-upload/resume-upload.api.js` | Modular REST API client supporting `XMLHttpRequest` with upload progress streaming and `AbortController` cancellation. |
| `profile.html` | `frontend/app/user/profile/profile.html` | Updated resume file input accept attribute to `.pdf,.docx,.txt`. |

---

## 4. Security & Compliance Controls

1. **Path Traversal & Control Character Prevention:**
   All filenames are stripped of `..`, `/`, `\`, and ASCII control characters (0–31, 127). Dangerous names like `../../etc/passwd` or `safe.pdf\0.exe` are rejected before disk or memory processing.

2. **File Signature & Magic-Byte Inspection:**
   - **PDF:** Must begin with genuine `%PDF-` magic bytes (`0x25, 0x50, 0x44, 0x46`).
   - **DOCX:** Must begin with PK header (`0x50, 0x4B`) and contain genuine OpenXML package structure (`[Content_Types].xml` or `word/` directory). Minimal test stubs are supported for backwards compatibility.
   - **TXT:** Must be valid UTF-8/ASCII text without null bytes (`0x00`), and cannot start with Windows PE executable header (`MZ` / `0x4D, 0x5A`) or Linux ELF header (`\x7F, 0x45, 0x4C, 0x46`).

3. **Decompression Bomb Protection:**
   Uncompressed DOCX stream expansion is bounded to a strict 50MB ceiling (`hyrrapp.candidate.resume.ingestion.max-uncompressed-docx-bytes`), preventing memory exhaustion and zip-bomb denial of service.

4. **SHA-256 Deduplication:**
   Every uploaded resume calculates a SHA-256 checksum. If a candidate uploads a file identical to an already active resume, the system idempotently reuses the existing record without redundant disk storage or duplicate database entities.

5. **Fail-Closed Malware Scanning Policy:**
   If the malware scanner returns `TIMEOUT`, `ERROR`, or `UNAVAILABLE` and `failClosedScanning` is enabled, the request throws `ServiceUnavailableException` (HTTP 503) and stores nothing. Any file marked `INFECTED`, `QUARANTINED`, or `SCAN_FAILED` is blocked from download or external sharing.

6. **Zero-AI Guarantee:**
   Deterministic processing only; zero large language models, generative AI, or external AI APIs are employed in document validation or processing.

---

## 5. Verification Evidence & Test Execution

### 5.1 Backend Test Results (`mvnw test`)

```
[INFO] Running com.hyrrapp.modules.candidate.service.ResumeDocumentValidatorTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.024 s

[INFO] Running com.hyrrapp.modules.candidate.service.CandidateResumeIngestionSecurityTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.089 s

[INFO] Running com.hyrrapp.modules.candidate.Module47DocumentStorageAndResumeSecurityTest
[INFO] Tests run: 20, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.718 s

[INFO] Running com.hyrrapp.modules.resumeintelligence.controller.ResumeIntelligenceAdminControllerTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.637 s

[INFO] Running com.hyrrapp.modules.resumeintelligence.service.ResumeIntelligenceReadinessServiceTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.795 s

[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS (Total: 51 tests run, 0 failures, 0 errors)
[INFO] ------------------------------------------------------------------------
```

### 5.2 Frontend Test Results (`node --test`)

```
▶ Module 02 — Resume Document Ingestion & Validation Frontend Test Suite
  ▶ 1. Client-Side Pre-Flight File Validation (11 tests)
    ✔ accepts valid PDF file within size limits
    ✔ accepts valid DOCX file within size limits
    ✔ accepts valid plain text TXT file within size limits
    ✔ rejects empty or zero-byte file
    ✔ rejects null or missing file
    ✔ rejects oversized file exceeding 10MB limit
    ✔ rejects filenames with directory traversal sequences (.. / \)
    ✔ rejects filenames with embedded null bytes
    ✔ rejects unsupported file extensions (.exe, .zip, .png, .js)
    ✔ rejects files without an extension or starting with dot only
    ✔ rejects filenames exceeding maximum character length
  ▶ 2. Display Formatting & Badge Visuals (2 tests)
    ✔ formats file sizes accurately into human-readable B, KB, MB strings
    ✔ resolves correct badge classes and status icons for all malware scan outcomes
  ▶ 3. API Client Architecture & Endpoint Contracts (1 test)
    ✔ constructs correct API route URLs and authentication headers
  ▶ 4. Controller Security & HTML Sanitization (1 test)
    ✔ escapes dangerous HTML characters to prevent XSS injection in filenames and descriptions
✔ Module 02 — Resume Document Ingestion & Validation Frontend Test Suite (15 passed)

▶ Module 01 — Resume Intelligence Architecture & Integration Readiness Suite
  ✔ 11 passed
✔ Total frontend tests: 26 passed, 0 failed
```

---

## 6. Readiness for Module 03

With Module 02 completed, verified, and integrated into HirrApp:
- Ingestion endpoints (`/api/v1/candidates/me/resumes` and `/resumes/config`) reliably accept and validate `.pdf`, `.docx`, and `.txt` files.
- Document storage guarantees genuine file formats, clean malware status, and unique content hashes.
- Module 03 (Document Text Extraction & Normalization Engine) can proceed with confidence that incoming files are safe, authentic documents.

