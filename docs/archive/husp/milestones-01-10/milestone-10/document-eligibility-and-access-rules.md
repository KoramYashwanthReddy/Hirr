# MODULE 10: DOCUMENT ELIGIBILITY AND ACCESS RULES

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 10 — Recruitment Content and Document Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This standard formalizes the document eligibility criteria, lifecycle state transitions, and search visibility resolution rules for recruitment documents in HUSP. Recruitment documents frequently contain sensitive personal, hiring, or organizational data. **Under no circumstances is a document made universally discoverable simply because it exists in PostgreSQL or storage.**

---

## 2. Document Visibility Resolution Matrix

The `RecruitmentDocumentSearchDocumentMapper` evaluates three primary dimensions:
1. `isActive` (`Boolean`): Operational lifecycle status.
2. `isPublic` (`Boolean`): Public visibility designation.
3. `verificationStatus` (`String`): Trust verification state (`VERIFIED`, `UNVERIFIED`, `PENDING_REVIEW`, `REJECTED`).

| `isActive` | `isPublic` | `verificationStatus` | Resolved `SearchVisibility` | Search Exposure Policy |
| :--- | :--- | :--- | :--- | :--- |
| `true` | `true` | `VERIFIED` | `SearchVisibility.PUBLIC` | Discoverable by all candidates, public searchers, and anonymous queries. |
| `true` | `true` | `UNVERIFIED` / `PENDING` | `SearchVisibility.COMPANY_INTERNAL` | Verification incomplete; barred from public search until verified. |
| `true` | `false` | Any status | `SearchVisibility.COMPANY_INTERNAL` | Private recruitment material; discoverable only by authorized hiring team / candidate. |
| `false` | Any | Any status | `SearchVisibility.DELETED` | Soft-deleted / tombstoned document; excluded from all operational queries. |

---

## 3. Supported Document Categories & Access Scoping

| Document Category | Primary Use Case | Default Access Scoping |
| :--- | :--- | :--- |
| `RESUME` | Candidate profile / application resume | **COMPANY_INTERNAL** (Hiring team for target job + uploading candidate). Never PUBLIC. |
| `COVER_LETTER` | Candidate application statement | **COMPANY_INTERNAL** (Hiring team for target job + uploading candidate). Never PUBLIC. |
| `APPLICATION_ATTACHMENT` | Candidate portfolio / work samples | **COMPANY_INTERNAL** unless explicitly flagged `isPublic=true` AND `VERIFIED`. |
| `QUALIFICATION_CERTIFICATE` | Degrees & certifications | **COMPANY_INTERNAL** (Verification team + candidate). |
| `INTERVIEW_EVIDENCE` | Interview notes / task submissions | **COMPANY_INTERNAL** (Interviewers + hiring managers). |
| `OFFER_DOCUMENT` | Employment contracts & offers | **COMPANY_INTERNAL** (HR admin + candidate). Strictly confidential. |
| `PORTFOLIO_SAMPLE` | Public portfolio samples | **PUBLIC** if verified; otherwise **COMPANY_INTERNAL**. |
| `OTHER` | Miscellaneous hiring collateral | **COMPANY_INTERNAL** by default. |

---

## 4. Query-Time Enforcement Expectations (Module 37 Preview)

1. **Mandatory Server-Side Filtering**: Client-supplied user IDs or tenant headers must never be accepted as proof of authorization. All access checks resolve server-side from Spring Security JWT claims.
2. **Public Stream Barrier**: All public search queries append:
   ```json
   {
     "bool": {
       "filter": [
         { "term": { "visibility": "PUBLIC" } },
         { "term": { "attributes.isPublic": true } },
         { "term": { "attributes.verificationStatus": "verified" } },
         { "term": { "attributes.isActive": true } }
       ]
     }
   }
   ```
3. **Internal Organization Queries**: Must supply authenticated `companyId` context, ensuring recruiters only discover documents belonging to their employer.

