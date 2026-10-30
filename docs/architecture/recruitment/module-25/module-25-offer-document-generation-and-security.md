# Module 25: Offer Document Generation & Security

## 1. Zero-Dependency PDF-1.4 Generation Engine

In enterprise environments, relying on heavy external PDF libraries (such as unmaintained or proprietary renderers) creates supply-chain risk and memory overhead. `OfferLetterPdfGenerator` is a pure-Java, zero-dependency PDF-1.4 generator engineered for high throughput, security, and document validity.

### 1.1 Technical Features:
- **Standards-Compliant PDF-1.4**:
  - Proper binary header (`%PDF-1.4`) and binary comment tag (`%\xE2\xE3\xCF\xD3`).
  - Structured PDF object hierarchy:
    - Object 1: Catalog (`/Type /Catalog`)
    - Object 2: Outlines (`/Type /Outlines`)
    - Object 3: Pages tree (`/Type /Pages`)
    - Object 4: Page object (`/Type /Page`, MediaBox `[0 0 612 792]` - Standard US Letter)
    - Object 5: Standard Helvetica font dictionary (`/BaseFont /Helvetica`)
    - Object 6: Stream content object (`/Length ... >> stream ... endstream`)
  - Precise cross-reference table (`xref`) with exact 10-digit byte offsets.
  - Final trailer with root catalog reference and `%%EOF` marker.
- **Defensive String Sanitization**:
  - All textual placeholders (candidate name, job title, company name, currency, numbers) are sanitized against PDF stream injection.
  - Characters `(`, `)`, and `\` are properly escaped as `\(`, `\)`, and `\\`.
- **Branded Layout**:
  - Formal company header with employment offer proclamation.
  - Detailed compensation breakdown table (Base salary, sign-on bonus, variable compensation, total target package).
  - Equity terms, benefits overview, and start date clauses.
  - Candidate signature and acceptance execution lines.

---

## 2. Integration with Module 19 Document Store

When an offer document is generated via `POST /api/v1/recruitment/offers/{id}/document`:
1. The PDF bytes are generated in-memory.
2. The SHA-256 checksum and exact byte count are computed.
3. The file is persisted via `ProfileDocumentStorageService.storeDocument(candidateId, filename, pdfBytes)`.
4. An `ApplicationDocument` entity is saved with:
   - `category = RecruitmentDocumentCategory.OFFER_DOCUMENT`
   - `mimeType = "application/pdf"`
   - `verificationStatus = DocumentVerificationStatus.VERIFIED`
   - `sha256Checksum` = computed hash
   - `fileSizeBytes` = exact length
5. `JobOffer.offerLetterDocumentId` is updated to link directly to this document record.

---

## 3. Document Download Security & Headers

When downloading the PDF (`GET /api/v1/recruitment/offers/{id}/document`):
- **Authorization**: Protected by tenant membership checks. Candidates and external recruiters from competing companies receive `403 Forbidden` / `401 Unauthorized`.
- **MIME Type**: Strictly declared as `application/pdf`.
- **Sanitized Filename**: Filenames are sanitized with regex `[^a-zA-Z0-9.-]` to prevent header injection or directory traversal:
  `Content-Disposition: attachment; filename="Employment_Offer_John_Candidate_80.pdf"`
- **Security Headers**: Includes `X-Content-Type-Options: nosniff`.

