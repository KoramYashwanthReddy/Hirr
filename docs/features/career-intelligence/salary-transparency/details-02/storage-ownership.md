# Module 47 — Data Ownership & Storage Boundaries

**System:** HirrApp Enterprise Recruitment Platform  
**Module:** 47 (Document Storage, Resume Management & Secure File Access)  
**Standard:** Explicit Data Ownership & Service Boundary Decoupling  

---

## 1. Relational Entity Ownership

| Entity | Table Name | Authoritative Domain | Primary Access Interface |
| :--- | :--- | :--- | :--- |
| `UserDocument` | `user_documents` | Candidate / User Domain | `UserDocumentRepository`, `CandidateResumeService` |
| `CompanyDocument` | `company_documents` | Company Domain | `CompanyDocumentRepository`, `CompanyDocumentService` |
| `VerificationDocument` | `verification_documents` | Verification Subsystem | `VerificationDocumentRepository`, `VerificationDocumentService` |
| `JobApplication` | `job_applications` | Application Domain | `JobApplicationRepository`, `JobApplicationService` |

---

## 2. Cross-Service Boundaries & Reference Protocol

### 2.1 The Application-Document Boundary
- The Application subsystem does **not** modify `user_documents`.
- `JobApplication` maintains a single primitive foreign reference:
  ```java
  @Column(name = "resume_document_id")
  private Long resumeDocumentId;
  ```
- This reference is set at creation/submission time and remains immutable throughout the lifecycle of the job application.
- Recruiter requests for resumes resolve through `CandidateResumeService.downloadApplicationResume` and `previewApplicationResume`, enforcing application ownership and recruitment permissions across service boundaries.

### 2.2 Physical Storage Path Ownership
The physical filesystem directory tree mirrors domain separation:
```
data/documents/
├── users/
│   └── {userId}/
│       └── {yyyy/MM}/
│           └── {uuid}-{safeFilename}
└── verification/
    └── {companyId}/
        └── {stageId}/
            └── {uuid}-{safeFilename}
```
Each subsystem writes and retrieves objects strictly within its own assigned path prefix. No cross-user or cross-company path access is permitted.
