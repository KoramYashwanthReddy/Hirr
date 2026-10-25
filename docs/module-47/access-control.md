# Module 47 — Access Control & Tenant Isolation Matrix

**System:** HirrApp Enterprise Recruitment Platform  
**Module:** 47 (Document Storage, Resume Management & Secure File Access)  
**Standard:** Fine-Grained Role-Based Access Control (RBAC) & Multi-Tenant Separation  

---

## 1. Access Control Matrix

The document management system enforces strict boundaries between candidate personal libraries and employer hiring workflows:

| Operation | Target Document | Permitted Roles | Required Preconditions | Failure Response |
| :--- | :--- | :--- | :--- | :--- |
| **Upload Resume** | New Document | `ROLE_USER` / Candidate | File <= 10MB; format in `[.pdf, .docx]`; magic bytes verified; clean scan; active count < 10 | `400 Bad Request` |
| **Upload Version** | Existing Document | `ROLE_USER` / Candidate | User must own parent resume; file <= 10MB; valid magic bytes; clean scan | `403 Forbidden` / `400 Bad Request` |
| **List Resumes** | Personal Library | `ROLE_USER` / Candidate | Returns only documents where `user_id == principal.id` and `active == true` | N/A (isolated query) |
| **Get Metadata** | Single Resume | `ROLE_USER` / Candidate | `user_id == principal.id` and `active == true` | `404 Not Found` |
| **Set Default** | Single Resume | `ROLE_USER` / Candidate | `user_id == principal.id` and `active == true` | `404 Not Found` |
| **Rename Resume** | Single Resume | `ROLE_USER` / Candidate | `user_id == principal.id`; safe filename characters | `400 Bad Request` / `404 Not Found` |
| **Soft Deactivate** | Single Resume | `ROLE_USER` / Candidate | `user_id == principal.id`; promotes next active resume to primary if deleted was primary | `403 Forbidden` |
| **Download Own** | Personal Resume | `ROLE_USER` / Candidate | `user_id == principal.id`; `scan_status != INFECTED / QUARANTINED` | `403 Forbidden` |
| **Preview Own** | Personal Resume | `ROLE_USER` / Candidate | `user_id == principal.id`; `scan_status != INFECTED / QUARANTINED` (returns CSP & nosniff headers) | `403 Forbidden` |
| **Create Share Token**| Personal Resume | `ROLE_USER` / Candidate | `user_id == principal.id`; `scan_status != INFECTED / QUARANTINED`; duration 1–1440 mins | `403 Forbidden` |
| **Revoke Share Token**| Personal Resume | `ROLE_USER` / Candidate | `user_id == principal.id`; matching token | `200 OK` |
| **Access Shared** | Shared Resume | Anyone with Token | Token exists and has not expired; document active and not quarantined | `404 Not Found` / `400 Bad Request` |
| **Recruiter Download**| App Attachment | `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_ADMIN` | Recruiter belongs to hiring company; `application.resumeDocumentId == resumeId`; not quarantined | `403 Forbidden` / `400 Bad Request` |
| **Recruiter Preview** | App Attachment | `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_ADMIN` | Same as download; returns inline stream with strict CSP and sandbox headers | `403 Forbidden` / `400 Bad Request` |

---

## 2. Insecure Direct Object Reference (IDOR) Hardening

1. **Candidate Scoping:** No document query is executed using only `id`. Every candidate query binds `user.getId()` into the repository lookup:
   ```java
   userDocumentRepository.findByIdAndUserIdAndActiveTrue(resumeId, user.getId())
   ```
2. **Cross-Tenant Recruiter Scoping:** Recruiters cannot query arbitrary `resumeId`s. They must supply both `applicationId` and `resumeId`. The service verifies that `application.getResumeDocumentId().equals(resumeId)` and that the recruiter is authorized to review that specific job application.
