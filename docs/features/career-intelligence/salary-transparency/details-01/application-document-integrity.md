# Module 47 — Application Document Integrity Specification

**System:** HirrApp Enterprise Recruitment Platform  
**Module:** 47 (Document Storage, Resume Management & Secure File Access)  
**Standard:** Legal Evidence Immutability & Application Snapshot Preservation  

---

## 1. Problem Statement & Integrity Challenge

In recruitment platforms, candidates continually refine and update their resumes. A naive architecture might link job applications directly to the candidate's dynamic profile or overwrite the underlying storage object when a new resume is uploaded.

This poses critical legal and operational risks:
- Recruiters could evaluate candidates based on qualifications different from what was originally submitted.
- Audits and compliance verifications (OFCCP, GDPR, labor standards) require immutable historical evidence of what document was submitted at the exact moment of application.
- If a candidate deletes a resume from their personal library, past hiring processes must not lose access to the submitted file.

---

## 2. HirrApp's Immutable Snapshot Guarantee

HirrApp solves this problem through an immutable snapshot reference model:

```
[Candidate Profile Library]                    [Employer Hiring System]
┌────────────────────────┐                    ┌────────────────────────┐
│     Resume v1 (501)    │ ◀────────────────  │   Job Application #88  │
│  is_primary: false     │  (Bound at submit) │   jobId: 104           │
│  is_active: false      │                    │   resumeDocumentId: 501│
└────────────────────────┘                    └────────────────────────┘
          ▲
          │ Candidate uploads version 2
          │ and deactivates version 1
┌────────────────────────┐
│     Resume v2 (502)    │
│  is_primary: true      │
│  is_active: true       │
└────────────────────────┘
```

### Key Invariants:
1. **Explicit Foreign Key Binding:** `JobApplication.resumeDocumentId` directly references the specific `UserDocument.id` chosen by the candidate or resolved from their active primary resume at submission time.
2. **Non-Destructive Storage Ingestion:** Every version is assigned a new UUID-based storage key (`users/{userId}/yyyy/MM/{uuid}-{safeFilename}`). Version 2 never overwrites Version 1's physical file on disk.
3. **Soft-Deactivation Retention:** When a candidate deactivates or removes a resume from their profile via `deactivateOrDeleteResume()`, the database record is updated to `is_active = false`. The database entity, SHA-256 checksum, and underlying physical storage object remain intact.
4. **Recruiter Authorization Verification:** Recruiter access routes verify `application.getResumeDocumentId().equals(resumeId)`. Even if `is_active == false` for the candidate's active profile, the recruiter can retrieve the submitted document because it is legitimately bound to the application.
