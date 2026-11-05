# Module 23 — Domain Registry and Capability Matrix

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 23 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Domain Capability Matrix

| Domain (`SearchEntityType`) | Public Code | Canonical Priority | OpenSearch Read Alias | OpenSearch Retrieval | Local Projection Fallback | Authorization Scope | Canonical ID Format |
|---|---|---|---|---|---|---|---|
| `JOB` | `job` | `1` | `hirrapp_jobs_read` | Supported | Supported (`JobSearchProjection`) | Public or Authenticated | `job:<entityId>` |
| `COMPANY` | `company` | `2` | `hirrapp_companies_read` | Supported | Supported (`CompanySearchProjection`) | Public or Authenticated | `company:<entityId>` |
| `CANDIDATE` | `candidate` | `3` | `hirrapp_candidates_read` | Supported | Supported (`CandidateSearchProjection`) | Authenticated privileged (`RECRUITER`/`ADMIN`) | `candidate:<entityId>` |
| `DOCUMENT` | `document` | `4` | `hirrapp_documents_read` | Supported | Not in local JPA fallback (`SKIPPED_UNSUPPORTED` in multi-domain local mode) | Authenticated privileged (`RECRUITER`/`ADMIN`) + Tenant-isolated | `document:<entityId>` |
| `RECRUITMENT_CONTENT` | `content` | `5` | `hirrapp_content_read` | Reserved (`SKIPPED_UNSUPPORTED`) | Reserved (`SKIPPED_UNSUPPORTED`) | Authenticated privileged (`RECRUITER`/`ADMIN`) + Tenant-isolated | `content:<entityId>` |

---

## 2. Default Universal Search Participation Rules

When a caller submits `POST /api/v1/search` without specifying `entityTypes`:
- **Anonymous / Candidate Principal:** Defaults to `["job", "company"]`.
- **Authenticated Privileged Principal (`ROLE_RECRUITER` / `ROLE_EMPLOYER` / `ROLE_ADMIN`):** Defaults to `["job", "company", "candidate"]`.
- **Explicit Domain Selection:** Callers may explicitly pass `entityTypes` (e.g., `["job", "company", "candidate", "document"]`), subject to role-based and tenant-isolation checks in `UnifiedSearchRequestValidator`.

