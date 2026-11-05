# MODULE 08: JOB LIFECYCLE AND PUBLICATION RULES

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 08 — Jobs and Job Requisition Search Index  
**Date**: November 2026  

---

## 1. Authoritative Job Lifecycle State Machine

HirrApp jobs undergo formal lifecycle transitions in PostgreSQL `job_postings`. The search platform derives search visibility directly from the authoritative `status` without inventing a separate state machine:

| Authoritative Status | Lifecycle Phase | Search Visibility Classification | Retrieval Eligibility |
| :--- | :--- | :--- | :--- |
| **`ACTIVE`** / **`PUBLISHED`** | Published & Live | `SearchVisibility.PUBLIC` | Retrievable by all job seekers, candidates, and authenticated users in public search. |
| **`DRAFT`** | Initial Authoring | `SearchVisibility.COMPANY_INTERNAL` | Visible exclusively to the authoring company's recruiters; barred from public search. |
| **`PENDING_APPROVAL`** | Internal Review | `SearchVisibility.COMPANY_INTERNAL` | Visible exclusively to the internal hiring team and hiring manager; barred from public search. |
| **`PAUSED`** | Sourcing On Hold | `SearchVisibility.COMPANY_INTERNAL` | Temporarily hidden from public search; internal analytics and applicant review preserved. |
| **`CLOSED`** / **`EXPIRED`** | Sourcing Concluded | `SearchVisibility.COMPANY_INTERNAL` | Closed to external applicants; preserved for internal audit and historical matching. |
| **`ARCHIVED`** / **`DELETED`** | Purged / Withdrawn | `SearchVisibility.DELETED` | Completely excluded from search results; queued for physical index removal. |

---

## 2. Accidental Exposure Prevention

1. **No Draft Exposure**: A database record existing in `job_postings` does not automatically make it searchable. Drafts are mapped to `SearchVisibility.COMPANY_INTERNAL`.
2. **Requisition Boundary**: Requisitions representing internal headcount budgets are retained within company boundaries and never published as public jobs until officially approved and transitioned to `ACTIVE`.
3. **Automated Expiration**: When `expires_at` is reached, downstream projections flag `status = CLOSED`, immediately switching the document visibility to `COMPANY_INTERNAL`.

