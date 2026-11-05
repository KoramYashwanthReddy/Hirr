# Reusable Resume & Document Kit

## 1. Document Kit Overview
The Reusable Resume & Document Kit enables candidates to maintain an organized portfolio of targeted resumes, transcripts, portfolios, and certifications within their Career Passport.

---

## 2. Document Attributes & Metadata
Each document tracked in the kit maintains rich metadata:
- `originalFilename`: Name of the uploaded file.
- `category`: Document classification (`RESUME`, `COVER_LETTER`, `TRANSCRIPT`, `CERTIFICATION`, `PORTFOLIO`).
- `primary`: Flag indicating the primary default document for quick application prefilling.
- `version`: Monotonically increasing revision number for tracking edits over time.
- `active`: Soft-delete status allowing candidates to retire outdated versions while retaining historical links.
- `fileSize`, `mimeType`, `fileChecksum`: Technical integrity properties ensuring malware verification and format compliance.

---

## 3. Targeted Resumes
Candidates frequently apply for different roles (e.g. "Platform Architect" vs. "Engineering Manager").
The Document Kit supports:
1. Labeling each resume draft with an operational title or focus.
2. Designating a single Primary Resume. When prefilling a new application, the primary resume is selected by default.
3. Overriding the selected resume in the application review drawer before submission.

---

## 4. Version Integrity Invariant
When a candidate submits an application with Resume Version 2 (`resumeDocumentId = 405`), and subsequently uploads Version 3 (`resumeDocumentId = 512`) or deletes Version 2:
- The historical job application record continues to reference `resumeDocumentId = 405`.
- Recruiters reviewing the historical application download the exact binary that existed at the moment of submission.
- Candidates retain full control of their current kit without destroying auditability.

