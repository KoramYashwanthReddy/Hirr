# Module 19 — Initial Document Management & Storage Audit Report

## 1. Executive Summary

This mandatory pre-implementation repository audit assesses the existing file storage, resume handling, document validation, security controls, database schemas, and frontend touchpoints across HirrApp before implementing **Module 19 — Recruitment Document, Resume & Evidence Management**.

---

## 2. Inventory of Existing Document Implementations

### 2.1 Candidate Resume & Profile Document Subsystem
- **Entity**: `com.hyrrapp.modules.user.entity.UserDocument` (table `user_documents`).
  - Fields: `id`, `user_id`, `original_filename`, `storage_reference`, `category` (default `RESUME`), `mime_type`, `file_size`, `file_checksum` (SHA-256), `is_primary`, `description`, `version`, `is_active`, `scan_status`, `parent_document_id`, timestamps.
  - Indexes: `idx_user_documents_user_id`, `idx_user_documents_user_category`, `idx_user_documents_user_primary`, `idx_user_documents_parent`, `idx_user_documents_active`.
- **Repository**: `com.hyrrapp.modules.user.repository.UserDocumentRepository`.
  - Supports queries by `userId`, `category`, `active`, `is_primary`, and parent-version hierarchy.
- **Service**: `com.hyrrapp.modules.candidate.service.CandidateResumeService` & `CandidateResumeServiceImpl`.
  - Handles resume upload (`.pdf`, `.docx`, max 10MB, max 10 active resumes per user), SHA-256 hashing, parent-child versioning (`uploadResumeVersion`), default selection, deactivation, and secure downloads.
- **Controller**: `com.hyrrapp.modules.candidate.controller.CandidateResumeController`.
  - Exposes endpoints under `/api/v1/candidates/me/resumes` and `/api/v1/candidates/applications/{applicationId}/resumes/{id}/download`.

### 2.2 Physical Storage Subsystem
- **Interface**: `com.hyrrapp.modules.user.service.ProfileDocumentStorageService`.
- **Implementation**: `com.hyrrapp.modules.user.service.impl.LocalFileSystemProfileDocumentStorageService`.
  - Storage Root: Configurable via `hyrrapp.profile.document.storage-dir` (default: `data/documents`).
  - Directory Structure: `users/{userId}/{yyyy/MM}/{uuidSuffix}-{sanitizedFilename}`.
  - Security Features:
    * Relative path traversal prevention using `Paths.get(...).normalize()`.
    * Checks `resolvedPath.startsWith(basePath)`.
    * Rejection of null bytes (`\0`).
    * Atomic write using temporary file and `StandardCopyOption.ATOMIC_MOVE`.
    * Separation of physical storage reference from public URLs.

### 2.3 Application Integration Subsystem (Modules 13–18)
- **Entity**: `com.hyrrapp.modules.application.entity.JobApplication`.
  - Column: `resume_document_id` (`BIGINT`, indexed with `idx_job_applications_resume_doc`).
  - Snapshot Integrity: When applying, candidate's selected resume ID is saved to `job_applications.resume_document_id`.
  - DTO: `JobApplicationResponse` maps `resumeDocumentId` and download URL.

### 2.4 Company & Verification Document Subsystem (Module 05)
- **Table**: `verification_documents` (used for employer KYB verification cases).
- **Scanner**: `com.hyrrapp.modules.company.scanner.DocumentMalwareScanner` (optional bean provider).

---

## 3. Gap Analysis for Module 19

| Capability Required in Module 19 | Current Repository State | Assessment & Action Required |
| :--- | :--- | :--- |
| **Resume Upload & Versioning** | Implemented in `CandidateResumeService` & `UserDocument` | **REUSE & PRESERVE**: Existing resume upload, version history, and default toggle work well. Must preserve existing APIs. |
| **Application Snapshot Preservation** | `JobApplication.resumeDocumentId` references `UserDocument.id` | **PRESERVE**: Deactivating/replacing a profile resume must never break or delete historical files referenced by `JobApplication`. |
| **Application Attachments & Recruitment Evidence** | No unified entity exists for candidate/recruiter attachments linked to applications | **IMPLEMENT**: Create canonical `ApplicationDocument` entity and `application_documents` table to store cover letters, certificates, assessment evidence, and interview attachments. |
| **Qualification & Evidence Verification Workflow** | No workflow exists to mark evidence as verified or rejected | **IMPLEMENT**: Provide controlled reviewer endpoints (`/verify`, `/reject`) with mandatory reviewer ID, timestamp, and rejection reason. Uploaded $\neq$ Verified. |
| **Multi-Tenant Scoping for Documents** | `UserDocument` is user-centric; recruiter access requires company checking | **ENFORCE**: `ApplicationDocument` must explicitly record `companyId` and enforce tenant authorization on all downloads and verification actions. |
| **File Signature / Magic Bytes Validation** | Basic extension checking exists in `CandidateResumeServiceImpl` | **ENHANCE**: Implement server-side magic-byte inspection (PDF `%PDF-`, PNG `\x89PNG`, JPEG `\xFF\xD8\xFF`, DOCX ZIP `PK\x03\x04`). |
| **Frontend Recruiter Evidence Workspace** | Candidate can upload resumes, but recruiter ATS lacks attachment & evidence viewing | **EXTEND**: Integrate document listing, download, and verification actions into recruiter client and ATS APIs. |

---

## 4. Canonical Model Decision

1. **Keep `UserDocument`** as the master profile-level document entity for candidates (`RESUME`, `COVER_LETTER`, `PORTFOLIO`).
2. **Introduce `ApplicationDocument`** as the recruitment-record-level entity binding files directly to a specific `JobApplication` and `Company`:
   - Attributes: `applicationId`, `companyId`, `candidateId`, `userDocumentId` (optional snapshot reference), `category` (`DocumentCategory`), `originalFilename`, `storageReference`, `mimeType`, `fileSize`, `fileChecksum`, `verificationStatus` (`UNVERIFIED`, `PENDING_REVIEW`, `VERIFIED`, `REJECTED`), `verifiedByUserId`, `verifiedAt`, `verificationNotes`, `isActive`.
3. **Storage Provider**: Reuse `ProfileDocumentStorageService` to manage atomic storage under `data/documents`, avoiding redundant storage silos.
4. **Zero AI**: Verification is strictly human-in-the-loop (authorized recruiter or hiring manager).

---

## 5. Security & Verification Constraints

- Database port remains `5432`.
- Strictly no destructive DDL.
- Private document paths must remain outside web root.
- Cross-company document downloads must fail with HTTP 403 / `UnauthorizedException`.

