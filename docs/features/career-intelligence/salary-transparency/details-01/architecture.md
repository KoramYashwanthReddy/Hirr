# Module 47 — Architecture: Document Storage, Resume Management & Secure File Access

**System:** HirrApp Enterprise Recruitment Platform  
**Module:** 47 (Document Storage, Resume Management & Secure File Access)  
**Architect:** Principal Enterprise Systems & Storage Architect  
**Status:** Canonical Reference Architecture  

---

## 1. Architectural Overview

HirrApp's document management architecture is designed around three fundamental tenets:
1. **Private-by-Default Isolation:** No document is ever stored in a web-accessible directory or publicly queryable bucket. All reads, downloads, and previews pass through authenticated and authorized application endpoints.
2. **Immutability of Submitted Records:** Once an authorized document version is attached to a job application or verification case, its reference and content snapshot are immutable. Subsequent modifications, versions, or soft-deletions in the candidate's personal profile library do not alter the evidence submitted to recruiters.
3. **Defense-in-Depth File Validation:** Every document undergoes multi-tiered validation prior to persistence:
   - Size limit validation (10MB max).
   - Filename normalization, null-byte stripping, and path traversal defense.
   - Genuine magic-byte inspection (`%PDF`, `PK` ZIP archive header for `.docx`).
   - Inline malware and executable payload scanning.
   - Cryptographic SHA-256 content checksumming.

```
                              ┌───────────────────────────────────────────────┐
                              │           Client / Browser Application        │
                              └──────────────────────┬────────────────────────┘
                                                     │ HTTPS / JWT Auth
                                                     ▼
                              ┌───────────────────────────────────────────────┐
                              │           Spring Security Filter Chain        │
                              │           (Authentication & Context)          │
                              └──────────────────────┬────────────────────────┘
                                                     │
                                                     ▼
                              ┌───────────────────────────────────────────────┐
                              │           CandidateResumeController           │
                              │  - /me/resumes (Upload, List, Version)        │
                              │  - /me/resumes/{id}/preview (CSP Protected)   │
                              │  - /applications/{id}/resumes/download        │
                              └──────────────────────┬────────────────────────┘
                                                     │
                                                     ▼
                              ┌───────────────────────────────────────────────┐
                              │          CandidateResumeServiceImpl           │
                              │  - Quota Enforcement (Max 10 active resumes)  │
                              │  - Magic-byte & Extension Validation          │
                              │  - Lineage & Primary State Management         │
                              └───────┬──────────────┬───────────────┬────────┘
                                      │              │               │
                 ┌────────────────────┘              │               └───────────────────┐
                 ▼                                   ▼                                   ▼
┌─────────────────────────────────┐ ┌─────────────────────────────────┐ ┌─────────────────────────────────┐
│     EnterpriseMalwareScanner    │ │  ProfileDocumentStorageService  │ │      Transactional Outbox       │
│  - EICAR Signatures             │ │  - Atomic Writes (tmp -> dest)  │ │  - candidate.resume.uploaded    │
│  - MZ/PE & ELF Headers          │ │  - Traversal Prevention         │ │  - candidate.resume.versioned   │
│  - Script Injection Patterns    │ │  - Partitioned Directory Tree   │ │  - candidate.resume.deleted     │
└─────────────────────────────────┘ └────────────────┬────────────────┘ └─────────────────────────────────┘
                                                     │
                                                     ▼
                                    ┌─────────────────────────────────┐
                                    │   Private Storage Filesystem    │
                                    │   data/documents/users/{userId} │
                                    └─────────────────────────────────┘
```

---

## 2. Component Structure and Boundary Isolation

### 2.1 Candidate Document Subsystem
- **Package:** `com.hyrrapp.modules.candidate` and `com.hyrrapp.modules.user`
- **Authoritative Entity:** `UserDocument`
- **Authoritative Repository:** `UserDocumentRepository`
- **Service Interfaces:** `CandidateResumeService`, `ProfileDocumentStorageService`
- **Controller:** `CandidateResumeController`

### 2.2 Corporate & Verification Document Subsystem
- **Package:** `com.hyrrapp.modules.company`
- **Authoritative Entities:** `CompanyDocument`, `VerificationDocument`
- **Scanning Engine:** `EnterpriseMalwareScanner` implementing `DocumentMalwareScanner`
- **Service:** `VerificationDocumentService`, `CompanyDocumentService`

### 2.3 Job Application Bridge
- **Package:** `com.hyrrapp.modules.application`
- **Integration Point:** `JobApplication.resumeDocumentId` directly references `UserDocument.id`.
- **Integrity Rule:** `JobApplicationServiceImpl.createApplication` and `submitApplication` bind the chosen or active primary resume version. Recruiter download/preview routes enforce that the requested resume ID matches the application's bound `resumeDocumentId`.

---

## 3. Storage Layer Abstraction

The storage abstraction is defined by `ProfileDocumentStorageService`:
```java
public interface ProfileDocumentStorageService {
    String storeDocument(Long userId, String originalFilename, byte[] content);
    byte[] retrieveDocument(String storageReference);
    boolean exists(String storageReference);
    void deleteDocument(String storageReference);
}
```

### Storage Characteristics:
1. **Deterministically Scoped Storage Path:**
   - Format: `users/{userId}/{yyyy/MM}/{uuid}-{safeFilename}`
   - Partitioning by Year and Month avoids inode saturation in high-volume enterprise clusters.
2. **Atomic Write Semantics:**
   - Files are written to a unique `.tmp` file within the target parent directory, then atomically moved (`StandardCopyOption.ATOMIC_MOVE`) to the target path.
   - Prevents partial read anomalies during concurrent requests.
3. **Canonical Normalization & Path Traversal Guard:**
   - Path resolution validates that `resolvedPath.normalize().startsWith(basePath)`. Any presence of `..` or null-bytes (`\0`) throws an immediate `SecurityException`.
