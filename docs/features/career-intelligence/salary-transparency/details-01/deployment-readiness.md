# Module 47 — Independent Deployment Readiness Assessment

**System:** HirrApp Enterprise Recruitment Platform  
**Module:** 47 (Document Storage, Resume Management & Secure File Access)  
**Assessor:** Principal Enterprise Architect & DevOps Engineering  
**Date:** 2026-10-25  

---

## 1. Readiness Classification Summary

Each deployment criterion is strictly evaluated based on architectural reality and evidence:

| # | Evaluation Dimension | Status | Evidence & Architectural Analysis |
| :-: | :--- | :---: | :--- |
| **1** | **Independent Maven Build & Package** | **PARTIALLY VERIFIED** | Packaged within the canonical `hyrrapp` Maven project root. Can be compiled and tested independently via `-Dtest=Module47*`, but currently deployed as part of the unified monolith jar. |
| **2** | **Independent Runtime & Startup** | **PARTIALLY VERIFIED** | Runs within the unified Spring Boot application runtime. Storage initialization is self-contained (`LocalFileSystemProfileDocumentStorageService`), creating isolated directory structures on startup. |
| **3** | **Externalized Configuration & Storage Paths** | **VERIFIED** | Storage root directory configured via `hyrrapp.profile.document.storage-dir:data/documents`. File size limits, allowed extensions, and malware scanner toggles (`app.security.malware-scanner.enabled`) are fully externalized. |
| **4** | **Explicit Data & Storage Ownership** | **VERIFIED** | Canonical entity `UserDocument` owns metadata; physical directory `users/{userId}/...` cleanly isolates candidate documents from verification evidence (`verification/{companyId}/...`). |
| **5** | **No Direct Cross-Service Table Access** | **VERIFIED** | `JobApplication` maintains only a primitive foreign ID reference (`resumeDocumentId`). Application queries do not execute direct joins or write mutations across user document tables. |
| **6** | **Documented API & Event Contracts** | **VERIFIED** | REST contracts (`/api/v1/candidates/me/resumes/**`) and Outbox event schemas (`candidate.resume.uploaded`, `candidate.resume.version_created`, `candidate.resume.default_changed`, `candidate.resume.deleted`) are rigorously documented. |
| **7** | **Independent Authorization Enforcement** | **VERIFIED** | RBAC enforced at service boundaries: candidates restricted to owned documents; recruiters restricted to applications within their company scope; anonymous access rejected. |
| **8** | **Storage & Scanner Failure Isolation** | **VERIFIED** | Storage I/O errors produce structured exceptions without leaking physical filesystem paths. Malware scanner timeouts/unavailability trigger graceful fallback status (`UNAVAILABLE`) without application crashes. |
| **9** | **Health & Readiness Observability** | **VERIFIED** | Spring Boot Actuator probes (`/actuator/health`, disk space monitoring) monitor storage health and filesystem availability. |
| **10**| **Independent Test & Contract Verification**| **VERIFIED** | Comprehensive Mockito integration suites (`Module47DocumentStorageAndResumeSecurityTest`, `CandidateProfileAndResumeManagementIntegrationTest`) execute without requiring external databases or cloud dependencies. |
| **11**| **Deployment & Storage Configuration** | **VERIFIED** | Filesystem storage operates cleanly across Unix/Windows environments; pluggable `ProfileDocumentStorageService` abstraction allows S3/MinIO cloud swapping without code changes. |
| **12**| **Recovery, Retention & Deletion Consistency**| **VERIFIED** | Atomic writes (`StandardCopyOption.ATOMIC_MOVE`) prevent partially written corrupted files. Soft-deactivation preserves submitted application evidence across service restarts. |

---

## 2. Extraction Path for Microservice Decoupling

If HirrApp chooses to extract Document Storage & Management into an autonomous microservice in the future:
1. **API Boundary:** The existing REST API surface (`/api/v1/candidates/me/resumes/**`) is already cleanly encapsulated under `CandidateResumeController`.
2. **Eventing:** Transactional Outbox events already decouple document state changes from asynchronous downstream processors.
3. **Database Separation:** The `user_documents` table can be extracted to a dedicated database schema, with the main application referencing documents solely by immutable UUID/ID via REST/gRPC.
