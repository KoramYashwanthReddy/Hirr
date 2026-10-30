# Module 19 — Resume Versioning & Application Snapshots Report

## 1. Scope & Objective

This report specifies how candidate profile resumes, version trees, and point-in-time application snapshots are preserved across recruitment lifecycles.

---

## 2. Resume Versioning Model

Candidates maintain their master resumes through `CandidateResumeService`:
1. **Initial Upload**:
   - Creates a root `UserDocument` with `version = 1`, `parent_document_id = null`.
   - Optionally flagged as `is_primary = true`.
2. **Subsequent Versioning**:
   - `uploadResumeVersion(parentResumeId, file)` creates a child `UserDocument` with `version = parent.version + 1`, `parent_document_id = rootResumeId`.
   - The version tree can be traversed through `getResumeVersions(resumeId)` via `findByParentDocumentIdOrIdOrderByVersionAsc`.
3. **Deactivation vs Deletion**:
   - When a candidate deletes a resume, the system performs a soft-deactivate (`is_active = false`).
   - The physical file on disk is retained indefinitely if referenced by an existing `job_applications.resume_document_id` or `application_documents.user_document_id`.

---

## 3. Application Snapshot Preservation

```mermaid
sequenceDiagram
    autonumber
    participant Candidate
    participant ApplyModal as Apply Job Modal
    participant AppService as JobApplicationService
    participant AppRepo as JobApplicationRepository
    participant AppDocRepo as ApplicationDocumentRepository
    participant Storage as File Storage

    Candidate->>ApplyModal: Selects Resume #777 (Version 1)
    ApplyModal->>AppService: submitApplication(jobId, resumeId=777)
    AppService->>AppRepo: save(application.resumeDocumentId = 777)
    Candidate->>Candidate: Later: Uploads Version 2 (Resume #888)
    Candidate->>Candidate: Deactivates Resume #777
    Note over AppRepo,Storage: Application #501 still holds resumeDocumentId = 777!
    participant Recruiter
    Recruiter->>AppService: Views Application #501
    AppService-->>Recruiter: Serves Resume #777 (Snapshot preserved!)
    Recruiter->>Storage: Downloads original file bytes from Snapshot
```

### Guarantees:
1. **No Silent State Overwrites**: When candidates edit, update, or replace their profile resume, previously submitted applications continue to point to the historical document record.
2. **Referential Integrity**: An application attachment linked via `ApplicationDocument` points to the exact file checksum and storage reference captured at application time.
3. **Multi-Application Sharing**: Multiple applications submitted during the same period can safely reference the same immutable physical file without data duplication.

