# Module 03: Document Text Extraction & Normalization Engine — Completion Report

**Application:** HirrApp Enterprise Resume Intelligence & Profile Enrichment  
**Module:** Module 03 — Document Text Extraction & Normalization Engine  
**Status:** COMPLETE & VERIFIED  
**Date:** November 2026  
**Security & Architecture Rule:** Deterministic processing; ZERO AI / LLM / external generative APIs.

---

## 1. Executive Summary

Module 03 establishes the deterministic document text extraction and normalization engine for HirrApp's Resume Intelligence platform. Building on Module 01 (Architecture & System Integration) and Module 02 (Secure Document Ingestion & Validation), Module 03 is responsible for transforming raw, securely stored multi-format resume documents (PDF, DOCX, TXT) into clean, normalized, traceable text ready for downstream structural section parsing (Module 06) and field extraction (Modules 07–09).

The implementation strictly adheres to the **zero-AI constraint**, executing entirely via deterministic Java 21 algorithms, Apache PDFBox 3.0.5, and Apache POI-OOXML 5.2.5.

---

## 2. Dependency & Architectural Foundation

### 2.1 Dependencies Added to `pom.xml`
- `org.apache.pdfbox:pdfbox:3.0.5`: Modern, secure PDF parsing engine utilizing the updated `Loader.loadPDF(byte[])` API.
- `org.apache.poi:poi-ooxml:5.2.5`: Enterprise OpenXML processor for Microsoft Word (`.docx`) documents with paragraph and table traversal.

### 2.2 Extraction Strategy Architecture
The extraction subsystem is organized under `com.hyrrapp.modules.resumeintelligence.extraction`:
```
com.hyrrapp.modules.resumeintelligence.extraction/
├── config/
│   └── ResumeExtractionProperties.java       # Configurable limits (size, timeout, thresholds)
├── dto/
│   └── ExtractionResultDto.java              # REST API response representation
├── extractor/
│   ├── DocumentFormatExtractor.java          # Strategy interface for format extractors
│   ├── PdfDocumentExtractor.java             # Apache PDFBox 3.0.5 implementation
│   ├── DocxDocumentExtractor.java            # Apache POI 5.2.5 implementation
│   └── TxtDocumentExtractor.java             # Safe UTF-8 / BOM / plain-text extractor
├── model/
│   ├── ExtractionDiagnostics.java            # Diagnostic warnings, engine metadata, OCR flag
│   ├── ExtractionResult.java                 # Domain result model (pages, text, diagnostics)
│   ├── ExtractionStatus.java                 # Status enum (COMPLETED, REQUIRES_OCR, etc.)
│   └── PageExtractionData.java               # Page-aware boundary tracking
├── normalizer/
│   └── TextNormalizer.java                   # Deterministic Unicode and text normalizer
└── service/
    ├── DocumentTextExtractionService.java    # Service contract
    └── impl/
        └── DocumentTextExtractionServiceImpl.java # Implementation with security & caching
```

---

## 3. Format-Specific Document Extractors

### 3.1 PDF Extraction (`PdfDocumentExtractor`)
- **Engine:** Apache PDFBox 3.0.5 via `Loader.loadPDF(byte[])`.
- **Layout Awareness:** Enables `PDFTextStripper.setSortByPosition(true)` to preserve visual reading order across multi-column resumes.
- **Page-Aware Extraction:** Iterates through pages (`1` to `N`), capturing page-by-page text, character count, and word count while respecting `maxPages` safeguards (default: 50).
- **Password & Encryption Detection:** Detects `PDDocument.isEncrypted()`; flags status as `ENCRYPTED` with informative diagnostic warnings.
- **Scanned Document Detection (OCR Diagnostic):** If total extracted characters across all pages are below threshold (default: 50 characters) or character density per page is `< 30` characters, marks `status = REQUIRES_OCR` and sets `diagnostics.requiresOcr = true`.
- **Resource Safeguards:** Enforces `maxTextLengthBytes` (default 500 KB) and truncates with warning if exceeded. Corrupted streams or parse errors are gracefully trapped and mapped to `CORRUPTED` or `FAILED`.

### 3.2 DOCX Extraction (`DocxDocumentExtractor`)
- **Engine:** Apache POI 5.2.5 via `XWPFDocument`.
- **Structural Traversal:** Iterates over body elements (`IBodyElement`) to preserve original document order between paragraphs and embedded tables.
- **Table Preservation:** Tabular structures (e.g. experience dates, skills matrices) are extracted row by row, concatenating cell text with pipe delimiters (` | `) to maintain relational context for subsequent parsers.
- **Empty Document Handling:** Documents containing zero non-whitespace characters are classified as `INSUFFICIENT_TEXT`.
- **Security:** In-memory `ByteArrayInputStream` avoids temp file artifacts on disk; zip slip and decompression bomb protections are enforced upstream by Module 02's validator.

### 3.3 Plain Text Extraction (`TxtDocumentExtractor`)
- **Character Encoding:** Safe UTF-8 decoding with fallback handling.
- **BOM Handling:** Detects and strips UTF-8 Byte Order Marks (`\uFEFF`).
- **Binary Rejection:** Inspects initial bytes for null characters (`\0`) or high ratio of non-printable control characters; rejects disguised binaries as `CORRUPTED`.
- **Line Ending Unification:** Converts CRLF/CR to standard LF (`\n`).

---

## 4. Deterministic Text Normalizer Engine (`TextNormalizer`)

The text normalizer provides consistent, standardized text representations across formats without loss of semantic meaning:

1. **Unicode Normalization:** Applies standard Unicode Normalization Form C (`NFC`).
2. **Whitespace Standardization:**
   - Normalizes non-breaking spaces (`\u00A0`, `\u2007`, `\u202F`), zero-width spaces (`\u200B`), and directional markers (`\u200E`, `\u200F`).
   - Normalizes Windows (`\r\n`) and legacy Mac (`\r`) line breaks to Unix LF (`\n`).
   - Collapses multiple horizontal spaces or tabs (`[ \t]+`) into a single space.
   - Collapses excessive blank lines (`\n{3,}`) into a maximum of two newlines (`\n\n`) to preserve paragraph boundaries without runaway spacing.
3. **Bullet Point Unification:** Unifies miscellaneous Unicode bullet characters (`•`, `●`, `▪`, `■`, `◆`, `◦`, `\u2022`, `\u25E6`, `\u25AA`, `\u25BA`) into standard `• `.
4. **Critical Technical Term Preservation:**
   - Strict regex safeguards ensure programming languages and frameworks are never damaged:
     - `C++`, `C#`, `.NET`, `ASP.NET`
     - `Node.js`, `Vue.js`, `Next.js`, `React.js`
     - `CI/CD`, `TCP/IP`, `RESTful`
   - Version identifiers (e.g. `Java 21`, `Python 3.12`, `v2.4.1`)
   - Standard contact tokens (emails, URLs, phone numbers) remain intact.

---

## 5. Security & Isolation Controls

1. **Candidate Ownership Enforcement:** Extraction operations verify that the authenticated candidate owns the target resume document (`candidateId` check against `UserPrincipal`).
2. **Fail-Closed Malware Verification:** Any document flagged as `QUARANTINED`, `INFECTED`, or missing completed scan validation is rejected with `AccessDeniedException` before extraction begins.
3. **In-Memory Zero-Disk Leakage:** All parsing and normalization occurs entirely in memory from storage byte arrays without creating temporary files in host `/tmp` directories.
4. **Denial-of-Service Defense:**
   - Configurable memory caps (`maxTextLengthBytes = 512,000`).
   - Page ceilings (`maxPages = 50`).
   - Max body elements (`maxParagraphs = 5,000`).
   - Execution timeout bounds (`extractionTimeoutMs = 15,000`).
5. **Transactional Event Audit:** Emits `candidate.resume.extracted` via the transactional outbox system upon successful extraction.

---

## 6. REST API Endpoints

Integrated into `com.hyrrapp.modules.candidate.controller.CandidateResumeController`:

| HTTP Method | Endpoint | Description | Consumes / Produces |
|---|---|---|---|
| `POST` | `/api/v1/candidates/me/resumes/{id}/extract` | Triggers deterministic text extraction & returns full extraction diagnostics | `*/*` -> `application/json` |
| `GET` | `/api/v1/candidates/me/resumes/{id}/extraction` | Retrieves existing/cached extraction result and diagnostics | `*/*` -> `application/json` |
| `GET` | `/api/v1/candidates/me/resumes/{id}/normalized-text` | Retrieves raw normalized text suitable for direct piping | `*/*` -> `text/plain; charset=utf-8` |

### Sample Response (`POST /api/v1/candidates/me/resumes/{id}/extract`):
```json
{
  "success": true,
  "message": "Resume text extracted successfully",
  "data": {
    "resumeId": 42,
    "status": "COMPLETED",
    "detectedFormat": "PDF",
    "pageCount": 2,
    "lineCount": 54,
    "wordCount": 480,
    "characterCount": 3120,
    "normalizedText": "Alex Morgan\nSenior Backend Engineer\n• C++ and Java 21 development\n• CI/CD and Kubernetes\n...",
    "rawText": "Alex Morgan\r\nSenior Backend Engineer\r\n\u25AA C++ and Java 21 development\r\n...",
    "diagnostics": {
      "extractionEngine": "Apache PDFBox 3.0.5",
      "requiresOcr": false,
      "extractionDurationMs": 48,
      "characterCount": 3120,
      "wordCount": 480,
      "lineCount": 54,
      "warnings": []
    },
    "extractedAt": "2026-11-05T22:15:00Z"
  }
}
```

---

## 7. Frontend Integration

Maintained strictly within the 4-file feature directory: `frontend/app/user/resume-upload/`:
1. `resume-upload.html`:
   - Added `Text Extraction` column in resumes table with extraction status badges.
   - Added interactive extraction modal (`#ru-extraction-modal`) with KPI dashboard chips (Status, Pages, Lines, Words, Chars, Engine).
   - Added diagnostic alerts box (detects scanned PDF / OCR requirement, warnings).
   - Added normalized vs. raw text tab toggle.
   - Added Copy Text and Download `.txt` buttons.
2. `resume-upload.css`:
   - Extraction badges (`ru-badge-extracted`, `ru-badge-ocr-needed`, `ru-badge-insufficient`, `ru-badge-corrupted`).
   - Monospace preview text container with smooth scroll and dark-mode compatibility.
   - KPI metrics grid and tab styling.
3. `resume-upload.api.js`:
   - `extractResumeText(resumeId)`: Triggers POST extraction.
   - `getResumeExtraction(resumeId)`: Fetches extraction metadata.
   - `getNormalizedResumeText(resumeId)`: Fetches plain text.
4. `resume-upload.js`:
   - `getExtractionBadge(status, requiresOcr)`: Maps extraction statuses to visual badges.
   - Modal lifecycle handlers, copy-to-clipboard feedback, and dynamic `.txt` blob download.

---

## 8. Test Verification Evidence

### 8.1 Backend Automated Tests
- `TextNormalizerTest`: 11 tests verifying NFC normalization, line ending conversion, whitespace collapse, bullet unification, and preservation of `C++`, `C#`, `.NET`, `Node.js`, `CI/CD`, emails, and URLs.
- `DocumentFormatExtractorTest`: 8 tests covering PDF extraction, scanned PDF detection (< 50 chars -> `REQUIRES_OCR`), encrypted PDF detection (`ENCRYPTED`), DOCX paragraph and table extraction, empty DOCX detection, TXT UTF-8 and BOM stripping, and binary/null byte rejection.
- `DocumentTextExtractionSecurityTest`: 5 tests validating candidate ownership checks, quarantine fail-closed rejection, scan pending rejection, extraction caching, and plain text retrieval.
- Regression suite: `ResumeDocumentValidatorTest`, `CandidateResumeIngestionSecurityTest`, `Module47DocumentStorageAndResumeSecurityTest`, `ResumeIntelligenceReadinessServiceTest`, `ResumeIntelligenceAdminControllerTest`.

### 8.2 Frontend Automated Tests
- `frontend/tests/resume-text-extraction.test.mjs`:
  - 10 tests for `getExtractionBadge` status and OCR flag mapping.
  - 4 tests for `ResumeUploadApi` extraction endpoints and error handling.
  - 3 tests for `ResumeUploadController` modal state, OCR warning display, and tab toggling.
- Full frontend test suite: **43 passing tests** across Modules 01, 02, and 03.

