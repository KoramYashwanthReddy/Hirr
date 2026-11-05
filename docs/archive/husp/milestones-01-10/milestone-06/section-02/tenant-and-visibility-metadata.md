# MODULE 06: TENANT AND VISIBILITY METADATA SPECIFICATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 06 — Canonical Search Document Model and Entity Registry  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Tenant Scoping Model

HirrApp defines **Employer Companies (`companyId`)** as the primary organizational multi-tenant boundary:
1. **Tenant-Scoped Entities (`JOB`)**:
   - Every job has an authoritative `companyId` linking it to the employer organization.
   - Enables recruiters to view both public and internal draft/paused jobs for their own organization while blocking competitor visibility.
2. **Global / Independent Entities (`COMPANY`, `CANDIDATE`)**:
   - Companies are global entities (`companyId = null` or self-referential `companyId = id`).
   - Candidates are individual job seekers whose public profiles are globally discoverable by authorized recruiters across all companies.

---

## 2. Visibility Lifecycle States (`SearchVisibility`)

```mermaid
stateDiagram-v2
    [*] --> PRIVATE: Candidate Creates Profile (public=false)
    [*] --> PUBLIC: Candidate Makes Profile Searchable
    [*] --> PUBLIC: Recruiter Publishes Job (status=ACTIVE)
    [*] --> COMPANY_INTERNAL: Recruiter Creates Job Draft
    
    PUBLIC --> COMPANY_INTERNAL: Recruiter Pauses Job
    COMPANY_INTERNAL --> PUBLIC: Recruiter Resumes Job
    PUBLIC --> DELETED: Recruiter Deletes Job
    COMPANY_INTERNAL --> DELETED: Job Removed
    
    DELETED --> [*]: Evicted from Search Index
```

### Visibility Rules:
- **`PUBLIC`**: Included in public search indexes. Returned to anonymous and authenticated users matching role permissions.
- **`COMPANY_INTERNAL`**: Filtered by `company_id = principal.getCompanyId()`. Only visible to coworkers in the same company.
- **`PRIVATE`**: Excluded from search queries unless requested by the resource owner or super admin.
- **`DELETED`**: Filtered out during index synchronization. Triggers document deletion in OpenSearch.

