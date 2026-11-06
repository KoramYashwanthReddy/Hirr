# Module 05: Resume Format Compatibility & Layout Adaptation Engine — Completion Report

**Application:** HirrApp Enterprise Resume Intelligence & Profile Enrichment  
**Module:** Module 05 — Resume Format Compatibility & Layout Adaptation Engine  
**Status:** COMPLETE & VERIFIED  
**Date:** November 2026  
**Security & Architecture Rule:** Deterministic processing; ZERO AI / LLM / external generative APIs.

---

## 1. Executive Summary

Module 05 introduces the **Resume Format Compatibility & Layout Adaptation Engine** for HirrApp's Enterprise Resume Intelligence & Profile Enrichment platform. Building directly upon Module 01 (Architecture Readiness), Module 02 (Secure Resume Ingestion & Validation), Module 03 (Deterministic Text Extraction & Normalization), and Module 04 (Domain Persistence & Immutable Versioning), this engine bridges the critical gap between raw extracted text and structured downstream parsing (Modules 06–12).

Real-world resumes vary widely in layout topology:
1. **Multi-column resumes** (two-column left rail / right rail, multi-column equal): In standard PDF line extraction, left and right rail text interleave line-by-line, corrupting sentences (e.g. skills juxtaposed with job titles). Module 05 detects column gutters and linearizes columns into logical reading order.
2. **Multi-page resumes with repeated headers/footers**: Candidate name, email, phone numbers, and page number strings ("Page X of Y") repeated across subsequent pages pollute body text and break section parsers. Module 05 detects and strips repeated top-of-page headers on pages 2+ and running footers across all pages.
3. **Table & visual grid based layouts**: Resumes using borderless tables or explicit cells are parsed into structured `TABLE_ROW` blocks.
4. **Hard-wrapped paragraphs**: Mid-sentence line wraps in paragraphs are unwrapped into flowing text with single spaces, while headings and bullet points are preserved.
5. **Technical term preservation**: Programming languages, frameworks, entities, and symbols (`Java 21`, `C++`, `C#`, `.NET`, `Node.js`, `CI/CD`, `REST API`, `PostgreSQL`, URLs, emails) are strictly preserved without damage.

The entire module executes **100% deterministically** using Java 21, Spring Boot, Spring Data JPA, and PostgreSQL, strictly fulfilling the **Zero-AI mandate**.

---

## 2. Architecture & Domain Model

```
ResumeVersion (resume_versions)
       │ 1
       │
       ▼ 1
ResumeLayoutAdaptationEntity (resume_layout_adaptations)
  ├── layout_profile: SINGLE_COLUMN | MULTI_COLUMN_LEFT_RAIL | MULTI_COLUMN_RIGHT_RAIL | MULTI_COLUMN_EQUAL | TABLE_BASED_LAYOUT | RAW_TEXT
  ├── compatibility_status: COMPATIBLE | COMPATIBLE_WITH_ADAPTATIONS | MULTI_COLUMN_ADAPTED | REQUIRES_OCR | INSUFFICIENT_TEXT | UNSUPPORTED_LAYOUT | FAILED
  ├── adapted_text: (linearized, normalized text ready for downstream section segmentation)
  ├── structural_blocks_json: [
  │     { pageNumber: 1, blockType: "HEADER", text: "...", orderIndex: 0, columnRole: "HEADER" },
  │     { pageNumber: 1, blockType: "COLUMN_BLOCK", text: "...", orderIndex: 1, columnRole: "LEFT_RAIL" },
  │     { pageNumber: 1, blockType: "COLUMN_BLOCK", text: "...", orderIndex: 2, columnRole: "RIGHT_RAIL" },
  │     { pageNumber: 1, blockType: "TABLE_ROW", text: "...", orderIndex: 3, columnRole: "TABLE" },
  │     { pageNumber: 1, blockType: "FOOTER", text: "...", orderIndex: 4, columnRole: "FOOTER" }
  │   ]
  ├── stripped_headers_count: Integer
  ├── stripped_footers_count: Integer
  └── warnings: String
```

### 2.1 Enums & Data Structures
- **`LayoutProfile` (`com.hyrrapp.modules.resumeintelligence.layout.enums.LayoutProfile`)**:
  - `SINGLE_COLUMN`: Standard single-column top-to-bottom reading flow.
  - `MULTI_COLUMN_LEFT_RAIL`: Two-column layout with narrow left sidebar (skills, contact, education) and wide right content (experience).
  - `MULTI_COLUMN_RIGHT_RAIL`: Two-column layout with wide left content and narrow right sidebar.
  - `MULTI_COLUMN_EQUAL`: Multi-column layout with balanced column widths.
  - `TABLE_BASED_LAYOUT`: Visual grid or table-cell based structured layout.
  - `RAW_TEXT`: Unstructured plain text without column or table demarcations.

- **`LayoutCompatibilityStatus` (`com.hyrrapp.modules.resumeintelligence.layout.enums.LayoutCompatibilityStatus`)**:
  - `COMPATIBLE`: Single-column, directly compatible.
  - `COMPATIBLE_WITH_ADAPTATIONS`: Layout adapted (headers/footers stripped, hard wraps unwrapped).
  - `MULTI_COLUMN_ADAPTED`: Multi-column layout successfully linearized into sequential reading blocks.
  - `REQUIRES_OCR`: Image-based/scanned document requiring OCR.
  - `INSUFFICIENT_TEXT`: Empty or < 30 characters.
  - `UNSUPPORTED_LAYOUT`: Corrupted or unparseable layout structure.
  - `FAILED`: Internal processing error.

- **`BlockType` (`com.hyrrapp.modules.resumeintelligence.layout.enums.BlockType`)**:
  - `HEADER`, `FOOTER`, `HEADING`, `PARAGRAPH`, `LIST_ITEM`, `TABLE_ROW`, `COLUMN_BLOCK`.

- **`LayoutBlock` & `LayoutAdaptationResult`**:
  - Immutable domain models capturing linearized content, page mapping, order indices, and column roles.

---

## 3. Database Persistence & Migrations

### 3.1 Migration Artifacts
- **Migration Script**: `src/main/resources/db/manual/V148_1__resume_intelligence_layout_adaptation.sql`
- **Cumulative Schema**: Appended to `src/main/resources/schema.sql` with the canonical `^^^` delimiter.

### 3.2 Table Definition: `resume_layout_adaptations`
- `id BIGSERIAL PRIMARY KEY`
- `resume_version_id BIGINT NOT NULL UNIQUE` (FK to `resume_versions` on delete cascade)
- `document_id BIGINT NOT NULL` (FK to `user_documents` on delete cascade)
- `candidate_id BIGINT NOT NULL` (FK to `users` on delete cascade)
- `layout_profile VARCHAR(50) NOT NULL`
- `compatibility_status VARCHAR(50) NOT NULL`
- `adapted_text TEXT`
- `structural_blocks_json TEXT`
- `stripped_headers_count INT NOT NULL DEFAULT 0`
- `stripped_footers_count INT NOT NULL DEFAULT 0`
- `warnings TEXT`
- `duration_ms BIGINT NOT NULL DEFAULT 0`
- `adapted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP`
- Indexes: `idx_resume_layout_version`, `idx_resume_layout_candidate`, `idx_resume_layout_doc`.

---

## 4. Layout Adaptation Engine Algorithms

1. **Header & Footer Stripping**:
   - Analyzes non-blank lines at top of page 1 to establish candidate banner profile.
   - On pages 2+, matches top lines against banner profile and strips repeated header lines.
   - Evaluates bottom lines on all pages against page number patterns (`Page \d+ of \d+`, `\d+ / \d+`, `-\s*\d+\s*-`) and strips them.
   - Preserves stripped items as structured `HEADER` and `FOOTER` blocks in `structural_blocks_json` without polluting the body text.
2. **Multi-Column Linearization**:
   - Scans lines for column gutters (4+ consecutive spaces between text segments).
   - Computes column width split ratio:
     - Ratio < 0.42 -> `MULTI_COLUMN_LEFT_RAIL`
     - Ratio > 0.58 -> `MULTI_COLUMN_RIGHT_RAIL`
     - Otherwise -> `MULTI_COLUMN_EQUAL`
   - Separates left and right segments into cohesive `COLUMN_BLOCK`s (`LEFT_RAIL` and `RIGHT_RAIL`) instead of interleaving text line-by-line.
3. **Table Adaptation**:
   - Detects ` | ` delimiters and grid markers, formatting cells into structured `TABLE_ROW` blocks.
4. **Hard-Wrap Unwrapping**:
   - Paragraph lines lacking terminal punctuation (`.`, `!`, `?`, `:`) are joined with single spaces.
   - Headings and list items (`• `, `- `, `* `, `\d+\. `) are strictly preserved on distinct lines.
5. **Technical Term Preservation**:
   - Symbols such as `C++`, `C#`, `.NET`, `Node.js`, `CI/CD`, `REST API`, `Java 21`, `PostgreSQL`, URLs, and emails are guaranteed never to be altered or split.

---

## 5. REST API Endpoints

The following REST endpoints are exposed via `CandidateResumeController` (`/api/v1/candidates`):

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/me/resumes/{id}/layout` | Retrieves latest layout adaptation for active resume |
| `GET` | `/me/resumes/{id}/versions/{versionNumber}/layout` | Retrieves layout adaptation for specific version |
| `POST` | `/me/resumes/{id}/adapt-layout` | Triggers deterministic layout adaptation and linearization |

All endpoints enforce candidate ownership and fail-closed quarantine policies.

---

## 6. Candidate Frontend UI Integration

Adhering strictly to the **4-file feature directory rule** in `frontend/app/user/resume-upload/`:
- **`resume-upload.html`**:
  - Added "Layout Profile" column to uploaded resumes table.
  - Added "Adapted Layout & Blocks" tab in the extraction modal.
  - Added KPI chips: Layout Profile, Blocks count.
  - Added structural blocks viewer container (`#ru-layout-blocks-box`).
  - Added "Adapt Layout" action button (`#ru-adapt-layout-btn`).
- **`resume-upload.css`**:
  - Layout badges: `.ru-badge-layout-single`, `.ru-badge-layout-multi`, `.ru-badge-layout-table`, `.ru-badge-layout-raw`, `.ru-badge-layout-ocr`.
  - Structural block card layout, block type pills (`HEADER`, `FOOTER`, `HEADING`, `COLUMN_BLOCK`, `TABLE_ROW`, `LIST_ITEM`, `PARAGRAPH`), column role tags, and monospace text styling.
- **`resume-upload.api.js`**:
  - Added `getResumeLayout(id)`, `getResumeVersionLayout(id, versionNumber)`, and `adaptResumeLayout(id)`.
- **`resume-upload.js`**:
  - Added `getLayoutProfileBadge(profile)`.
  - Integrated layout data loading in parallel with extraction.
  - Implemented `renderLayoutBlocks()` and tab switching between normalized text, raw text, and structural blocks.
  - Enriched version history timeline with layout profile and compatibility chips.

---

## 7. Verification Evidence

### 7.1 Automated Backend Test Results
- **Engine Unit Tests**: `ResumeLayoutAdaptationEngineTest.java` (single-column, left rail, right rail, table-based, repeated header stripping, footer stripping, hard-wrap unwrapping, technical terms, OCR, low text).
- **Security & Service Tests**: `ResumeFormatCompatibilitySecurityTest.java` (unauthenticated rejection, IDOR prevention, quarantine blocking, inactive document rejection, persistence verification).

### 7.2 Automated Frontend Test Results
- **Node Test Suite**: `frontend/tests/resume-layout-adaptation.test.mjs` (13 tests passing).
- **Cumulative Resume Intelligence Frontend Tests**: 63 passing tests across Modules 01–05.

