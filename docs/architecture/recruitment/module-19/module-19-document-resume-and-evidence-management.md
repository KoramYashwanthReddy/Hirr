# Module 19 — Recruitment Document, Resume & Evidence Management Architecture

## 1. Executive Summary

Module 19 establishes a unified, enterprise-grade **Recruitment Document, Resume & Evidence Management** subsystem for HirrApp. Building upon the existing resume subsystem (`UserDocument` and `CandidateResumeService`), Module 19 introduces application-level document tracking, qualification evidence management, human-in-the-loop verification workflows, magic-byte file signature validation, and multi-tenant document isolation.

Key Architectural Tenets:
- **Separation of Profile and Application Documents**: Master resumes and profile certificates are managed by `UserDocument`. Point-in-time application attachments, interview documents, and qualification evidence are managed by `ApplicationDocument`, preserving historical application snapshot integrity.
- **Private, Traversal-Safe Storage**: All files are stored privately in server-controlled file hierarchies (`data/documents/users/...`) with collision-resistant paths, strict path normalization, and null-byte prevention. No files reside in public web directories.
- **Deep Content Validation**: Uploads are verified for size ($\le 10\text{ MB}$), allowed extensions, magic bytes/signatures (PDF `%PDF-`, PNG `\x89PNG`, JPEG `\xFF\xD8\xFF`, DOCX ZIP `PK\x03\x04`), and rejection of active HTML/script injection.
- **Controlled Evidence Verification**: Uploaded evidence is **never** automatically verified. It enters as `UNVERIFIED` and requires explicit verification or rejection by an authorized company reviewer with mandatory reason tracking.
- **Zero AI Dependency**: All validation, hashing, storage, and verification policies are 100% deterministic and auditable.

---

## 2. High-Level Architecture & Component Map

```mermaid
flowchart TD
    subgraph ClientLayer["1. Client Layer"]
        C1["Candidate Portal (Apply Modal / Profile)"]
        C2["Recruiter ATS Workspace"]
    end

    subgraph Controllers["2. REST API Controllers"]
        R1["RecruitmentDocumentController<br/>/api/recruitment/documents"]
        R2["CandidateApplicationDocumentController<br/>/api/v1/candidates/applications/{id}/documents"]
        R3["CandidateResumeController<br/>/api/v1/candidates/me/resumes"]
    end

    subgraph ServiceLayer["3. Service & Validation Layer"]
        S1["RecruitmentDocumentService"]
        S2["CandidateResumeService"]
        V1["FileContentValidator<br/>(Size, Extension, Magic Bytes, HTML/XSS)"]
        P1["CompanyAccessPolicyService<br/>(Tenant Authorization)"]
    end

    subgraph StorageLayer["4. Storage & Persistence"]
        ST["ProfileDocumentStorageService<br/>(data/documents, Atomic Move, Traversal Check)"]
        D1[("application_documents")]
        D2[("user_documents")]
        D3[("job_applications")]
        D4[("super_admin_audit_logs")]
    end

    C1 --> R2
    C1 --> R3
    C2 --> R1
    R1 --> S1
    R2 --> S1
    R3 --> S2
    S1 --> V1
    S1 --> P1
    S1 --> ST
    S1 --> D1
    S1 --> D3
    S1 --> D4
    S2 --> ST
    S2 --> D2
```

---

## 3. Core Engine Components

1. **`FileContentValidator`**:
   - Performs pre-persistence inspection of upload payload.
   - Enforces 10MB ceiling, safe filename normalization, and allowed extensions (`.pdf`, `.docx`, `.doc`, `.png`, `.jpg`, `.jpeg`).
   - Inspects file headers for magic bytes to prevent renamed executables or spoofed MIME types.
   - Computes SHA-256 cryptographic checksum.

2. **`RecruitmentDocumentService`**:
   - Manages application-specific attachments, qualification evidence, and review states.
   - Enforces candidate ownership on submission and company tenant isolation on review.
   - Manages reviewer attribution, verification timestamps, and rejection reasons.
   - Handles safe document deactivation (`isActive = false`) while retaining underlying physical files for audit history.

3. **`LocalFileSystemProfileDocumentStorageService`**:
   - Canonical physical storage engine utilizing atomic temporary file writes and directory normalization.
   - Prevents directory traversal attacks (`basePath.resolve().normalize()`).

