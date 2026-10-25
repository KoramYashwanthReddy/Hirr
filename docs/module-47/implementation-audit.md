# Module 47 — Document Storage, Resume Management & Secure File Access: Implementation Audit

**Module:** 47 of 57  
**System:** HirrApp Enterprise Recruitment & Career Platform  
**Status:** AUDITED & IN PROGRESS  
**Auditor:** Principal Enterprise Architect, Security & Storage Engineering  
**Date:** 2026-10-25  

---

## 1. Executive Summary

Module 47 provides a production-grade document management and storage system that securely stores, organizes, uploads, downloads, previews, versions, and shares resumes and authorized recruitment documents across HirrApp.

A thorough codebase audit reveals that HirrApp already possesses robust canonical foundations:
- **Canonical Storage Abstraction:** `ProfileDocumentStorageService` and its implementation `LocalFileSystemProfileDocumentStorageService` provide atomic writes, sanitized relative paths, strict path traversal defense (`..`, null-byte elimination), and year/month partitioning (`users/{userId}/yyyy/MM/{uuid}-{safeFilename}`).
- **Canonical Candidate Resume Domain:** `UserDocument` and `UserDocumentRepository` track document ID, owning user, original filename, storage reference, MIME type, file size, SHA-256 checksum, primary flag, version, active status, scan status, parent document ID, and timestamps.
- **Candidate Resume Controller & Service:** `CandidateResumeController` and `CandidateResumeServiceImpl` provide upload, versioning (`uploadResumeVersion`), default/primary resume selection (`setDefaultResume`), soft deletion (`deactivateOrDeleteResume`), candidate downloads, and authorized recruiter application downloads.
- **Enterprise Malware Scanner:** `DocumentMalwareScanner` and `EnterpriseMalwareScanner` detect EICAR signatures, Windows PE (MZ) masquerades, Linux ELF binaries, and script/shell injection (`<script`, `wscript.shell`, `powershell`).
- **Application Attachment Binding:** `JobApplication` explicitly binds `resumeDocumentId`, preserving immutable submission references even if candidates subsequently update, replace, or deactivate resumes in their profile library.

---

## 2. Existing Canonical Implementations & File Locations

| Component | File Path | Responsibilities |
| :--- | :--- | :--- |
| **User Document Entity** | [UserDocument.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/entity/UserDocument.java) | Canonical JPA entity tracking metadata, checksums, versions, primary flags, and scan states. |
| **User Document Repository** | [UserDocumentRepository.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/repository/UserDocumentRepository.java) | Spring Data JPA repository for document queries by user, primary flag, version lineage, and active status. |
| **Storage Abstraction** | [ProfileDocumentStorageService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/service/ProfileDocumentStorageService.java) | Interface defining `storeDocument`, `retrieveDocument`, `exists`, `deleteDocument`. |
| **Filesystem Storage Provider** | [LocalFileSystemProfileDocumentStorageService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/service/impl/LocalFileSystemProfileDocumentStorageService.java) | Private-by-default filesystem storage with atomic temp-file creation, traversal prevention, and directory isolation. |
| **Resume Service Contract** | [CandidateResumeService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/candidate/service/CandidateResumeService.java) | Defines upload, versioning, default toggle, metadata lookup, soft deletion, and download operations. |
| **Resume Service Implementation** | [CandidateResumeServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/candidate/service/impl/CandidateResumeServiceImpl.java) | Validates size (10MB max), extensions (`.pdf`, `.docx`), magic bytes (`%PDF`, `PK`), SHA-256 calculation, and access control. |
| **Candidate Resume Controller** | [CandidateResumeController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/candidate/controller/CandidateResumeController.java) | REST endpoints under `/api/v1/candidates/me/resumes` and `/api/v1/candidates/applications/{applicationId}/resumes/{id}/download`. |
| **Enterprise Malware Scanner** | [EnterpriseMalwareScanner.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/scanner/EnterpriseMalwareScanner.java) | Signature and pattern scanner for EICAR, executables (MZ/ELF), and shell scripts. |
| **Job Application Entity** | [JobApplication.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/application/entity/JobApplication.java) | Tracks `resumeDocumentId` pointing to immutable `UserDocument` records. |
| **Job Application Service** | [JobApplicationServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/application/service/impl/JobApplicationServiceImpl.java) | Binds candidate's specified or primary active resume to submitted applications. |

---

## 3. Supported Storage Backends

1. **Private Local Filesystem (Active Canonical Backend):**
   - Base path configured via `hyrrapp.profile.document.storage-dir` (default: `data/documents`).
   - Stored outside web roots (`public/` or `static/`). No direct HTTP URL serves these files directly.
   - Files are stored with sanitized names and UUID prefixes: `users/{userId}/{yyyy/MM}/{uuid}-{safeFilename}`.
   - Atomic write operations: temp file written and atomically renamed (`StandardCopyOption.ATOMIC_MOVE`).
   - Canonical path normalization checks prevent directory traversal (`..`).
2. **Pluggable Object Storage Architecture:**
   - Interface `ProfileDocumentStorageService` permits swapping or extending with S3-compatible cloud object storage (e.g. AWS S3, MinIO, GCP Cloud Storage) using private-bucket configurations without altering controller or service contracts.

---

## 4. Existing Document Types and Access Policies

### Document Categories
- `RESUME` — Candidate resumes and CV documents.
- `COVER_LETTER` — Application cover letters.
- `PORTFOLIO` — Candidate portfolio or sample works.
- `CERTIFICATE` — Verification and training certificates.
- `VERIFICATION_EVIDENCE` — Company registration and identity evidence.

### Access Control Rules
1. **Candidate Own Resumes:**
   - Authenticated candidate can upload, view metadata, download, preview, create versions, and rename display names for documents where `user_id == principal.id`.
2. **Recruiter / Hiring Manager Application Resumes:**
   - Recruiter with role `ROLE_RECRUITER` or `ROLE_HIRING_MANAGER` can download/preview a resume **only** if the resume is bound as `resumeDocumentId` to a valid `JobApplication` within their authorized scope.
   - Recruiters **cannot** enumerate or browse the candidate's private resume library.
3. **Cross-Tenant & IDOR Protection:**
   - Attempting to download or modify another user's document produces `403 Forbidden` (`AccessDeniedException`).
   - UUIDs or numeric IDs do not bypass ownership checks.
4. **Soft Deactivation Preservation:**
   - Deleting a resume sets `is_active = false`. The file bytes and metadata remain preserved so existing submitted applications continue to access the exact historical resume snapshot.

---

## 5. Identified Gaps and Missing Functionality

1. **Inline Preview Endpoints:**
   - The current API only exposes attachment downloads (`/download`).
   - Missing explicit secure inline preview endpoints (`/api/v1/candidates/me/resumes/{id}/preview` and `/api/v1/candidates/applications/{appId}/resumes/{id}/preview`) with `Content-Disposition: inline` and strict security headers (`nosniff`, `Content-Security-Policy: default-src 'none'; frame-ancestors 'none'; sandbox`).
2. **Malware Scanner Integration in Candidate Resumes:**
   - While `EnterpriseMalwareScanner` was built for verification documents, `CandidateResumeServiceImpl` set `scanStatus("UNSCANNED")` without invoking the scanner.
   - Need to wire `DocumentMalwareScanner` into `CandidateResumeServiceImpl` with fail-closed quarantine/rejection on threat detection.
3. **Resume Display Name Renaming:**
   - Missing endpoint to update resume display name or description without re-uploading file bytes.
4. **Temporary Tokenized Share References:**
   - Missing capability for candidates to generate a short-lived, revocable sharing link or token for external sharing when needed.
5. **Storage Quotas Integration:**
   - Enforce max active resumes limit per candidate (e.g. 10 documents) to prevent denial of service and storage exhaustion.
6. **Unified Documentation Suite:**
   - Need complete Module 47 technical documentation set covering architecture, security, validation, versioning, application integrity, access control, retention, and deployment readiness.

---

## 6. Implementation Plan

1. **Phase 1: Domain & Service Extension:**
   - Extend `CandidateResumeService` and `CandidateResumeServiceImpl` to:
     - Integrate `DocumentMalwareScanner` for inline virus/malware inspection during upload and versioning.
     - Add `previewResume(UserPrincipal, Long id)` and `previewApplicationResume(UserPrincipal, Long appId, Long id)`.
     - Add `renameResume(UserPrincipal, Long id, String newName, String description)`.
     - Enforce fail-closed check on quarantined/infected files.
     - Enforce storage quota limits (max 10 active resumes per candidate).
2. **Phase 2: Controller & API Hardening:**
   - Add preview endpoints with strict security headers:
     - `Content-Disposition: inline; filename="..."`
     - `Content-Security-Policy: default-src 'none'; frame-ancestors 'none'; sandbox`
     - `X-Content-Type-Options: nosniff`
     - `Cache-Control: private, no-cache, no-store, must-revalidate`
   - Add rename endpoint `PATCH /api/v1/candidates/me/resumes/{id}`.
3. **Phase 3: Frontend Integration:**
   - Audit candidate profile resume management UI and recruiter application viewer.
   - Ensure support for preview modals, renaming, version listing, and clean error feedback.
4. **Phase 4: Comprehensive Verification:**
   - Implement comprehensive automated test suite `Module47DocumentStorageAndResumeSecurityTest.java` covering:
     - Magic-byte validation (`%PDF`, `PK`) and MIME-type spoofing rejection.
     - Path traversal attacks (`../../`) and null-byte injection.
     - Malware scanning detection (EICAR rejection, script injection rejection).
     - Inline preview headers and security restrictions.
     - Application attachment immutability upon primary change or resume deactivation.
     - IDOR and cross-user isolation.
     - Storage quota enforcement.
5. **Phase 5: Technical Documentation & Final Report:**
   - Produce all 12 required documents in `docs/module-47/`.
