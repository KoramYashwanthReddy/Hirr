# MODULE 10: CONTENT AND DOCUMENT DOMAIN AUDIT

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 10 — Recruitment Content and Document Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This domain and entity audit discovers, inspects, and formalizes the authoritative sources of recruitment-related content, file attachments, candidate documents, and verification evidence across HirrApp. HUSP adheres strictly to the architectural invariant that PostgreSQL and dedicated domain storage services remain the authoritative systems of record. OpenSearch serves exclusively as an index-optimized, read-only inverted index projection of approved metadata, with confidential document bodies and sensitive physical file locations strictly protected.

---

## 2. Discovered Authoritative Document Entities & Systems

Our repository inspection revealed two primary database entities governing recruitment documents and user attachments in HirrApp:

| Entity Name | Source Package | Table Name | Authoritative Purpose |
| :--- | :--- | :--- | :--- |
| `ApplicationDocument` | `com.hyrrapp.modules.recruitment.entity` | `application_documents` | Application-scoped candidate evidence, submitted resumes, certificates, and compliance verification audit records. |
| `UserDocument` | `com.hyrrapp.modules.user.entity` | `user_documents` | User-scoped profile documents, master resumes, portfolio links, and file scanning records. |
| `RecruitmentDocumentSearchProjection` | `com.hyrrapp.search.model` | `search_document_projections` | Read-optimized search projection table aggregating approved document metadata for HUSP ingestion. |
| `SearchDocumentEnvelope` | `com.hyrrapp.search.document` | `hirrapp_documents_v1` (OpenSearch) | Canonical inverted index representation with strict dynamic mappings, custom analyzers, and privacy filtering. |

---

## 3. Discovered Document Categories

Through inspection of `com.hyrrapp.modules.recruitment.enums.RecruitmentDocumentCategory`, the following controlled document categories are officially supported by HirrApp:

1. `RESUME`: Primary candidate curriculum vitae submitted for an application or uploaded to user profile.
2. `COVER_LETTER`: Candidate introductory letter addressing a specific job opportunity.
3. `APPLICATION_ATTACHMENT`: Supplementary material attached to a job application (e.g. references, work samples).
4. `QUALIFICATION_CERTIFICATE`: Formal university degree or government-recognized qualification.
5. `PROFESSIONAL_CERTIFICATION`: Industry certifications (e.g., AWS Certified Solutions Architect, PMP, CISSP).
6. `EDUCATION_EVIDENCE`: Academic transcripts, marksheets, and enrollment verification.
7. `ASSESSMENT_EVIDENCE`: Technical assessment results, coding test outputs, or screening scorecards.
8. `INTERVIEW_EVIDENCE`: Structured interview recordings or notes approved for hiring team review.
9. `OFFER_DOCUMENT`: Formal offer letter or employment agreement (strictly confidential; internal only).
10. `PORTFOLIO_SAMPLE`: Design portfolios, publications, or code samples intended for public or candidate review.
11. `OTHER`: Miscellaneous recruitment-related documentation.

---

## 4. Existing Storage Architecture & Text Extraction Capabilities

* **File Storage System**: Physical binary documents are stored in local filesystem storage (`LocalFileSystemProfileDocumentStorageService`) or external cloud object storage (S3-compatible bucket via `storageReference`).
* **Storage Reference Secrecy**: The `storageReference` attribute contains physical paths (e.g., `s3://hyrrapp-secure-vault/resumes/cand_2048_resume.pdf` or `/var/data/uploads/...`). **These storage references are strictly barred from the search index** to prevent exposing internal infrastructure topology or object keys.
* **Text Extraction Reality**: The current codebase does not include an arbitrary OCR pipeline or binary PDF parser for full-text extraction of untrusted file binaries. Instead, recruitment content discovery is powered by:
  1. High-fidelity metadata (`title`, `originalFilename`, `documentCategory`, `mimeType`, `fileSize`).
  2. Approved, verified `contentSummary` strings generated during application submission or verification review.
  3. Structured tags and classification categories.

---

## 5. Architectural Invariants Enforced

1. **Zero Document Storage Duplication**: HUSP does not duplicate binary file storage, create new upload endpoints, or replace `RecruitmentDocumentService`.
2. **Access-Gated Discoverability**: No recruitment document is universally searchable merely because it exists in PostgreSQL or S3.
3. **Strict Minimization**: Storage references, signing tokens, verification review notes, and financial offer details are excluded by mapping validators.

