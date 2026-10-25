# HIRRAPP PROFILES PLATFORM — MODULE 08 REPORT
## Resume, CV, Profile Documents and Secure File Management

**Author:** HirrApp Engineering & Profiles Platform Architecture Team  
**Date:** October 19, 2026  
**Module:** Module 08 of 28  
**Status:** `COMPLETE`  
**Automated Regression Suite:** 83 / 83 Tests Passing (0 Failures, 0 Errors, 0 Skipped)

---

### 1. Executive Summary

Module 08 establishes a complete, production-grade, and tamper-resistant document management subsystem for the HirrApp Profiles Platform. Designed with inspiration from LinkedIn and Naukri profile document lifecycles, candidates can securely upload, list, retrieve, update metadata for, select primary resumes from, download, and delete resumes, CVs, cover letters, and other professional documents.

Every document uploaded undergoes strict layered server-side validation:
1. HTTP request and size limit checks (10MB maximum limit).
2. Extension allowlist checking (`.pdf`, `.docx`, `.doc`, `.txt`, `.rtf`, `.odt`).
3. Filename sanitization protecting against null-bytes, control characters, and path traversal sequences (`..`, `/`, `\`).
4. Magic-byte inspection for binary signatures (`%PDF` for PDFs and PK ZIP directory headers for OpenXML DOCX).
5. Cryptographic SHA-256 content checksum computation for auditability and deduplication verification.
6. Safe, isolated filesystem storage outside the public web root (`data/documents/users/{userId}/{yyyy/MM}/{uuid}-{filename}`) with atomic filesystem writes and path traversal containment.
7. Relational metadata persistence in PostgreSQL with foreign key constraints, cascaded deletion, and indexing on `(user_id, is_primary)`.
8. Strict Insecure Direct Object Reference (IDOR) prevention across all operations, coupled with privacy redaction ensuring private documents are never exposed on public profile views.
9. Real frontend integration connecting the candidate profile document UI (`modal-resume`, `form-resume`, `btn-download-resume`) to authoritative backend REST endpoints.

---

### 2. Initial Codebase Findings

1. **Database Schema:** Module 04 established core profile tables (`user_profiles`, `user_experiences`, `user_educations`, `user_certifications`, etc.). Module 08 required a dedicated `user_documents` relational table storing document metadata separately from binary content.
2. **Storage Subsystem:** Local invoice storage had an established pattern in `LocalFileSystemInvoiceStorageService` utilizing relative keys, UUID prefixes/suffixes, and path traversal validation. Module 08 adapted and refined this pattern for candidate documents via `ProfileDocumentStorageService` and `LocalFileSystemProfileDocumentStorageService`.
3. **Frontend Document Modals:** In `src/main/resources/static/app/user/profile/`:
   - `profile.html` included `#sec-resume`, `#modal-resume`, and `#form-resume`.
   - `profile.js` previously featured client-only mocks displaying toast notifications without sending network requests.
   - `api-client.js` converted all JavaScript objects passed in `body` via `JSON.stringify()`, which corrupted `FormData` multipart uploads. This was corrected to allow genuine multipart boundaries.
4. **Public Profile Privacy:** In `ProfileServiceImpl.java`, `getFullProfileByUserId()` already filtered private contact information for non-owners. Module 08 integrated document list redaction into this existing pipeline so public profile visitors cannot view or scrape private documents.

---

### 3. Existing Infrastructure Reused

- **Security & Principal Context:** Reused `UserPrincipal` and `@AuthenticationPrincipal` for owner identity resolution and authority checks.
- **API Response Wrapper:** Reused standard `com.hyrrapp.common.api.ApiResponse<T>` for consistent JSON envelopes across all document endpoints.
- **Notification Subsystem:** Reused `NotificationService` to fire candidate notifications upon document upload, metadata updates, and deletions.
- **Follow & Network Context:** Reused `ProfileIdentityService` to preserve viewer relation metrics on candidate profiles.
- **Database & Migration Strategy:** Extended `src/main/resources/schema.sql` and manual migration scripts following existing PostgreSQL DDL standards.

---

### 4. Files Created

1. `src/main/java/com/hyrrapp/modules/user/entity/UserDocument.java`: JPA entity for PostgreSQL table `user_documents`.
2. `src/main/java/com/hyrrapp/modules/user/repository/UserDocumentRepository.java`: Spring Data JPA repository for document queries (`findByUserIdOrderByCreatedAtDesc`, `findByUserIdAndPrimaryTrue`, etc.).
3. `src/main/java/com/hyrrapp/modules/user/service/ProfileDocumentStorageService.java`: Pluggable storage abstraction for document bytes (`storeDocument`, `retrieveDocument`, `exists`, `deleteDocument`).
4. `src/main/java/com/hyrrapp/modules/user/service/impl/LocalFileSystemProfileDocumentStorageService.java`: Production filesystem implementation with atomic temp-file writes, directory hashing, and path containment validation.
5. `src/test/java/com/hyrrapp/modules/profile/ProfileDocumentsAndSecureStorageTest.java`: Comprehensive JUnit 5 and Mockito automated test suite (19 test cases) covering validation, storage, CRUD, IDOR, and controller contracts.

---

### 5. Files Modified

1. `src/main/resources/schema.sql`: Appended `user_documents` table schema, foreign keys, and indexes.
2. `src/main/java/com/hyrrapp/modules/user/dto/profile/FullProfileResponse.java`: Added `private List<DocumentDTO> documents;` and inner static DTO class `DocumentDTO`.
3. `src/main/java/com/hyrrapp/modules/user/service/ProfileService.java`: Added interface methods for document listing, getById, upload, updateMetadata, download, setPrimaryResume, and delete.
4. `src/main/java/com/hyrrapp/modules/user/service/impl/ProfileServiceImpl.java`: Implemented document lifecycle operations with validation, magic-byte checks, SHA-256 computation, ownership verification, and public profile redaction.
5. `src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java`: Added RESTful endpoints for `/api/profile/documents`, `/api/profile/documents/{id}`, `/api/profile/documents/{id}/primary`, `/api/profile/documents/{id}/download`.
6. `src/main/resources/static/js/core/api-client.js`: Enhanced `apiClient.request()` to support `FormData` instances without forcing JSON serialization or overriding browser multipart headers.
7. `src/main/resources/static/app/user/profile/profile.api.js`: Added document client methods (`getDocuments`, `getDocumentById`, `uploadDocument`, `updateDocumentMetadata`, `setPrimaryResume`, `downloadDocument`, `deleteDocument`).
8. `src/main/resources/static/app/user/profile/profile.js`: Connected `form-resume` upload handler and `btn-download-resume` download handler to real backend endpoints.
9. `src/main/resources/static/app/user/profile/user-profile-main/profile-main.api.js`: Updated `uploadResume` method to target `/api/profile/documents` with category `RESUME`.
10. `src/test/java/com/hyrrapp/modules/profile/ProfileApiContractsAndValidationTest.java`: Injected mocks for new `ProfileServiceImpl` constructor parameters.
11. `src/test/java/com/hyrrapp/modules/profile/PersonalProfileAndAccountIdentityTest.java`: Injected mocks for new `ProfileServiceImpl` constructor parameters.
12. `src/test/java/com/hyrrapp/modules/profile/ProfessionalExperienceAndEducationTest.java`: Injected mocks for new `ProfileServiceImpl` constructor parameters.
13. `src/test/java/com/hyrrapp/modules/profile/ProfessionalSkillsProjectsCertificationsAchievementsTest.java`: Injected mocks for new `ProfileServiceImpl` constructor parameters.

---

### 6. Database and Migration Changes

#### PostgreSQL DDL (`user_documents` table)

```sql
CREATE TABLE IF NOT EXISTS user_documents (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    storage_reference VARCHAR(500) NOT NULL,
    category VARCHAR(50) NOT NULL DEFAULT 'RESUME',
    mime_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    file_checksum VARCHAR(64),
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    description VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_documents_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_user_documents_user_id ON user_documents(user_id);
CREATE INDEX IF NOT EXISTS idx_user_documents_user_primary ON user_documents(user_id, is_primary);
```

---

### 7. Storage Architecture

- **Root Location:** Configured via `hyrrapp.profile.document.storage-dir` (defaults to `data/documents/` outside web root).
- **Directory Layout:** Structured as `data/documents/users/{userId}/{yyyy/MM}/{uuid8}-{sanitizedFilename}`.
- **Path Traversal Protection:** Every storage reference is normalized against the storage root. Any attempt to reference files containing `..`, absolute root escapes, or non-child paths throws `SecurityException`.
- **Atomic Persistence:** Files are written to a temporary file (`.tmp`) within the target directory and atomically moved into place via `StandardCopyOption.ATOMIC_MOVE`, preventing partial or corrupted files from being accessible.
- **Safe Retrieval & Deletion:** The controller streams files using `byte[]` chunks with headers `X-Content-Type-Options: nosniff` and `Content-Disposition: attachment; filename="{safeFilename}"`. Deleting a document removes both the PostgreSQL record and the physical storage file.

---

### 8. Actual Document Categories and File Formats Supported

#### Document Categories
- `RESUME` (Default)
- `CV`
- `COVER_LETTER`
- `PORTFOLIO`
- `CERTIFICATE`
- `OTHER`

#### Supported Formats & Magic-Byte Validation
| Extension | MIME Type | Magic Byte Signature Check |
|-----------|-----------|---------------------------|
| `.pdf` | `application/pdf` | Header must begin with `%PDF` (`0x25 0x50 0x44 0x46`) |
| `.docx` | `application/vnd.openxmlformats-officedocument.wordprocessingml.document` | Header must begin with PK zip signature (`0x50 0x4B`) |
| `.doc` | `application/msword` | Allowed extension with binary safety checks |
| `.txt` | `text/plain` | Plaintext documents |
| `.rtf` | `application/rtf` | Rich text documents |
| `.odt` | `application/vnd.oasis.opendocument.text` | OpenDocument text |

*Executable formats (`.exe`, `.sh`, `.bat`, `.cmd`, `.jar`, `.js`, `.py`) and arbitrary unknown extensions are strictly rejected with HTTP 400 `BadRequestException`.*

---

### 9. Actual File-Size Limits and Configuration Locations

- **Application Document Limit:** 10 MB (10,485,760 bytes) enforced in `ProfileServiceImpl.java`.
- **Multipart Upload Configuration:** Defined in Spring Boot multipart properties (`spring.servlet.multipart.max-file-size=10MB`, `spring.servlet.multipart.max-request-size=10MB`).
- **Storage Directory Configuration:** `hyrrapp.profile.document.storage-dir` (default: `data/documents`).

---

### 10. Implemented API Routes

| Method | Endpoint | Description | Auth Required |
|--------|----------|-------------|---------------|
| `GET` | `/api/profile/documents` | List all documents belonging to authenticated candidate | `USER`, `ADMIN`, `SUPER_ADMIN` |
| `GET` | `/api/profile/documents/{id}` | Retrieve metadata of specific document | Owner or Admin |
| `POST` | `/api/profile/documents` | Upload new resume, CV, or document (Multipart) | `USER`, `ADMIN`, `SUPER_ADMIN` |
| `PATCH` | `/api/profile/documents/{id}` | Update document description or toggle primary flag | Owner or Admin |
| `PUT` | `/api/profile/documents/{id}/primary` | Explicitly set document as candidate's primary resume | Owner or Admin |
| `GET` | `/api/profile/documents/{id}/download` | Secure binary file download with safe download headers | Owner or Admin |
| `DELETE` | `/api/profile/documents/{id}` | Delete document metadata and remove file from storage | Owner or Admin |

---

### 11. Authentication and Authorization Rules

1. **Authentication:** All document operations require an authenticated JWT bearer token (`@AuthenticationPrincipal UserPrincipal`).
2. **Owner Isolation (IDOR Protection):** Every operation (`GET /api/profile/documents/{id}`, `PATCH`, `PUT /primary`, `download`, `DELETE`) verifies:
   ```java
   if (!doc.getUser().getId().equals(user.getId())) {
       throw new AccessDeniedException("You do not have permission to access/modify this document");
   }
   ```
3. **Public Profile Concealment:** When a viewer inspects another candidate's profile via `GET /api/profile/{userId}`, `FullProfileResponse.getDocuments()` is explicitly redacted to an empty collection unless the viewer is the candidate themselves or a system administrator.
4. **Primary Resume Exclusivity:** Setting a document as primary automatically unsets any prior primary resume for that candidate within a transactional boundary (`@Transactional`).

---

### 12. Storage / Database Consistency Strategy

To address the fallibility of dual-write operations between a relational database and filesystem storage:
1. **Upload Sequence:**
   - Content is written to physical storage first.
   - If storage write fails, an exception is thrown before any database transaction commits.
   - If metadata persistence fails, the storage file is cleaned up via compensating action.
2. **Deletion Sequence:**
   - Document metadata is removed from PostgreSQL.
   - The storage file is physically deleted via `documentStorageService.deleteDocument()`.
   - Any storage I/O exception during cleanup is safely logged with warning severity so database state remains authoritative and untracked orphans can be audited.

---

### 13. Frontend Integration

1. **API Client (`/js/core/api-client.js`):**
   - Fixed `apiClient.request()` to detect `FormData` instances and omit automatic `Content-Type: application/json` and `JSON.stringify()`, allowing the browser to set proper multipart boundaries.
2. **Profile API Service (`profile.api.js`):**
   - Added `getDocuments()`, `getDocumentById()`, `uploadDocument(formData)`, `updateDocumentMetadata(id, desc, isPrimary)`, `setPrimaryResume(id)`, `downloadDocument(id)`, and `deleteDocument(id)`.
3. **Profile Page (`profile.js`):**
   - Wired `#form-resume` submit handler to compile `FormData`, invoke `profileApi.uploadDocument(formData)`, disable submit controls with "Uploading..." text, update UI resume filename and timestamp, and notify the candidate with a success toast.
   - Wired `#btn-download-resume` to lookup the primary resume document, invoke `profileApi.downloadDocument(id)`, generate a temporary browser object URL, trigger download, and revoke the object URL.
4. **Main Profile API (`user-profile-main/profile-main.api.js`):**
   - Updated `uploadResume(file)` to post to `/api/profile/documents` with category `RESUME`.

---

### 14. Automated Testing

A dedicated test suite `ProfileDocumentsAndSecureStorageTest` containing 19 comprehensive unit and integration tests was implemented and executed:

1. `uploadDocument_validPdf_success`: Tests PDF upload, %PDF magic-byte validation, SHA-256 calculation, primary flag assignment, storage invocation, and database persistence.
2. `uploadDocument_validDocx_success`: Tests DOCX upload with PK magic bytes.
3. `uploadDocument_emptyFile_rejected`: Asserts empty file throws `BadRequestException`.
4. `uploadDocument_oversizedFile_rejected`: Asserts files exceeding 10MB throw `BadRequestException`.
5. `uploadDocument_disallowedExtension_rejected`: Asserts `.exe` files throw `BadRequestException`.
6. `uploadDocument_spoofedMagicBytes_rejected`: Asserts renamed text files pretending to be `.pdf` throw `BadRequestException`.
7. `uploadDocument_pathTraversal_rejected`: Asserts path traversal filenames (`../../etc/passwd.pdf`) throw `BadRequestException`.
8. `getDocuments_success`: Tests authenticated document listing ordered by creation date.
9. `getDocumentById_idor_accessDenied`: Tests IDOR protection when accessing another user's document.
10. `downloadDocument_owner_success`: Tests byte retrieval for document owner.
11. `downloadDocument_idor_accessDenied`: Tests IDOR download prevention for non-owners.
12. `setPrimaryResume_updatesPreviousAndNewPrimary`: Tests primary resume reassignment and old primary clearing.
13. `setPrimaryResume_idor_accessDenied`: Tests IDOR rejection when attempting to set primary on another user's document.
14. `deleteDocument_success`: Tests document deletion with storage cleanup.
15. `deleteDocument_idor_accessDenied`: Tests IDOR rejection when attempting to delete another user's document.
16. `getFullProfile_publicViewer_documentsRedacted`: Tests redaction of documents on public profile views.
17. `localFileSystemStorage_lifecycle_success`: Tests physical file storage, reading, and deletion on temporary directory.
18. `localFileSystemStorage_pathTraversal_rejected`: Tests path traversal security exception in `LocalFileSystemProfileDocumentStorageService`.
19. `profileController_endpoints_responseContracts`: Tests controller response envelopes, status codes, and `Content-Disposition`/`X-Content-Type-Options: nosniff` headers.

---

### 15. Commands Executed

```powershell
# 1. Compile and execute Module 08 test suite
.\mvnw.cmd test "-Dtest=ProfileDocumentsAndSecureStorageTest"

# 2. Compile and execute full Profiles Platform regression test suite (Modules 02 to 08)
.\mvnw.cmd test "-Dtest=CanonicalProfileDataArchitectureTest,ProfileDatabaseSchemaAndIntegrityTest,ProfileApiContractsAndValidationTest,PersonalProfileAndAccountIdentityTest,ProfessionalExperienceAndEducationTest,ProfessionalSkillsProjectsCertificationsAchievementsTest,ProfileDocumentsAndSecureStorageTest"
```

---

### 16. Actual Build and Test Results

```
[INFO] Running Module 02: Canonical Personal Profile, Company Profile, and Membership Data Architecture Tests
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.120 s
[INFO] Running Module 05: Core Personal Profile and Account Identity Management Tests
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.089 s
[INFO] Running Module 06: Professional Experience, Employment History and Education Management Tests
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.109 s
[INFO] Running Module 07: Skills, Projects, Certifications, Achievements and Portfolio Management Tests
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.094 s
[INFO] Running Module 03: Profile API Contracts, Validation, and Privacy Regression Tests
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.162 s
[INFO] Running Module 04: Profile Database Schema, Migrations, Constraints and Data Integrity Tests
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.055 s
[INFO] Running Module 08: Resume, CV, Profile Documents and Secure File Management Tests
[INFO] Tests run: 19, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.180 s
[INFO] 
[INFO] Results:
[INFO] Tests run: 83, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  38.352 s
[INFO] Finished at: 2026-10-19T18:38:49+05:30
```

---

### 17. Known Issues and Limitations

1. **Antivirus & Malware Scanning:** While magic-byte validation and extension restrictions prevent executable payload storage, an asynchronous antivirus daemon (e.g., ClamAV ICAP scanner) should be integrated in production environments as an extra defence-in-depth layer.
2. **Object Storage (S3/GCS):** The filesystem storage abstraction `ProfileDocumentStorageService` is designed for seamless extension. For multi-node cloud deployments, an `S3ProfileDocumentStorageService` implementation can be plugged in by implementing `ProfileDocumentStorageService`.
3. **Resume Parsing / OCR:** Automatic resume text extraction and ATS keyword matching are stubbed in UI preview and will be fully coupled with document parsing pipelines in the candidate discovery and matching roadmap.

---

### 18. Manual Verification Instructions

1. **Upload Resume:**
   - Log in as a candidate user.
   - Navigate to `/app/user/profile/profile.html`.
   - Click "Update / Upload resume" to open `#modal-resume`.
   - Select a valid PDF (`resume.pdf`), click "Upload & Re-score".
   - Verify that the card displays the filename, timestamp updates to "updated just now", and a green success toast appears.
2. **Download Resume:**
   - Click the download icon button on the resume card.
   - Verify the browser initiates download of the exact uploaded file with header `Content-Disposition: attachment; filename="resume.pdf"`.
3. **Verify IDOR Protection:**
   - Attempt to call `GET /api/profile/documents/{id}/download` with a document ID belonging to another user.
   - Verify server returns HTTP 403 Forbidden with `AccessDeniedException`.
4. **Verify Public Profile Redaction:**
   - View the profile as another non-admin user (`GET /api/profile/{userId}`).
   - Verify `documents` is an empty array `[]`.

---

### 19. Recovery and Cleanup Considerations

- Temporary files created during atomic writes (`doc-write-*.tmp`) are located in the user directory and automatically replaced or cleaned up upon completion.
- When deleting a document, physical file removal is attempted immediately. In the event of a storage provider failure, database records remain safely deleted and warnings are logged for scheduled disk-sweeper audits.

---

### 20. Roadmap Next Step

Recommend proceeding to:  
**Module 09 — Candidate Career Preferences, Job Preferences and Recruiter Availability.**
