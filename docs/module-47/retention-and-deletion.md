# Module 47 — Retention, Archiving & Deletion Policies

**System:** HirrApp Enterprise Recruitment Platform  
**Module:** 47 (Document Storage, Resume Management & Secure File Access)  
**Standard:** Compliance-Aware Retention & Asynchronous Storage Lifecycle Management  

---

## 1. Document Lifecycle States

HirrApp models the document lifecycle across explicit discrete states:

```
                  ┌──────────────┐
                  │   UPLOADED   │
                  └──────┬───────┘
                         │
        ┌────────────────┼────────────────┐
        │ Scan CLEAN     │ Scan INFECTED  │
        ▼                ▼                ▼
┌──────────────┐ ┌──────────────┐ ┌──────────────┐
│  AVAILABLE   │ │ QUARANTINED  │ │ SCAN_FAILED  │
└──────┬───────┘ └──────┬───────┘ └──────────────┘
       │                │
       │ Soft Delete    │ Administrative Purge
       ▼                ▼
┌──────────────┐ ┌──────────────┐
│  DEACTIVATED │ │   DELETED    │
│ (Preserved)  │ │ (Physically) │
└──────────────┘ └──────────────┘
```

---

## 2. Retention Rules by Document Category

### 2.1 Candidate Personal Library Resumes
- **Candidate Deletion Action:** Soft-deactivation (`doc.setActive(false)`).
- **Behavior:** The resume is immediately excluded from active listings (`listResumes`) and cannot be selected for future job applications.
- **Physical Retention:** The underlying object in storage is preserved if the document ID is bound to any historical `JobApplication`. This ensures recruiters who previously received the resume maintain access to the candidate's submitted credentials throughout the statutory retention period (e.g. 1–3 years for labor compliance).

### 2.2 Verification Evidence Documents
- Managed under the automated retention engine: `DATA_RETENTION_CLEANUP` background job handler.
- Documents associated with completed verification cases are retained according to the company's compliance tier before scheduled physical purge.

### 2.3 Quarantined Files
- Files failing security scans with `INFECTED` signatures are rejected prior to persistence in the candidate resume workflow.
- In administrative flows, quarantined files are isolated in restricted storage where only authorized security administrators can inspect or purge them.

---

## 3. Storage Reconciliation & Orphan Prevention

When physical file deletions are performed:
1. The database record is marked `PENDING_DELETION`.
2. The storage service deletes the physical file from disk via `deleteDocument(storageReference)`.
3. If deletion succeeds, the database record is updated or removed.
4. If physical deletion fails (e.g. disk lock or permission error), the record remains marked `PENDING_DELETION` for the next scheduled reconciliation pass, preventing orphaned disk storage.
