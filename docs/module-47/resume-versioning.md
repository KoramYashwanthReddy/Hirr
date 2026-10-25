# Module 47 — Resume Versioning & Lineage Specification

**System:** HirrApp Enterprise Recruitment Platform  
**Module:** 47 (Document Storage, Resume Management & Secure File Access)  
**Standard:** Non-Destructive Versioning & Traceable Document Lineage  

---

## 1. Document Versioning Model

HirrApp supports structured, non-destructive versioning for candidate resumes.

### 1.1 Lineage Tracking Properties
Each `UserDocument` stores:
- `id`: Unique surrogate primary key.
- `parent_document_id`: The root ancestor document ID for the version series.
- `version`: Integer version number (starts at 1, increments sequentially: 2, 3...).
- `is_primary`: Flag denoting whether this version represents the candidate's active default resume.
- `is_active`: Flag indicating whether this document is active or soft-deactivated.

```
                  ┌────────────────────────┐
                  │      Resume v1         │
                  │  id: 501               │
                  │  parentDocumentId: null│
                  │  version: 1            │
                  │  isPrimary: false      │
                  │  isActive: true        │
                  └───────────┬────────────┘
                              │
                              ▼
                  ┌────────────────────────┐
                  │      Resume v2         │
                  │  id: 502               │
                  │  parentDocumentId: 501 │
                  │  version: 2            │
                  │  isPrimary: true       │
                  │  isActive: true        │
                  └────────────────────────┘
```

---

## 2. Version Creation Lifecycle

When `uploadResumeVersion(principal, parentResumeId, file, description)` is invoked:
1. Ownership verification: The requester must be the owner of `parentResumeId`.
2. Lineage calculation: The root ID is determined (`parentDoc.getParentDocumentId() != null ? parentDoc.getParentDocumentId() : parentDoc.getId()`).
3. Next version number: `parentDoc.getVersion() + 1`.
4. Primary state inheritance: If the parent document was primary, the new version becomes primary, and the parent document's `is_primary` flag is atomically toggled to `false`.
5. Event emission: A `candidate.resume.version_created` domain event is emitted to the Transactional Outbox.
6. Cache invalidation: Candidate profile and dashboard Redis caches are evicted.

---

## 3. Querying Version Lineage

The version history endpoint `GET /api/v1/candidates/me/resumes/{id}/versions` returns the chronological progression of all versions in the series ordered by version ascending (`ORDER BY version ASC`).
