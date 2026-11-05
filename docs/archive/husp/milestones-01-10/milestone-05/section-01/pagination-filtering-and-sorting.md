# MODULE 05: PAGINATION, FILTERING, AND SORTING SPECIFICATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 05 — Search API Standards and Implementation Conventions  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Pagination Standards

HUSP standardizes on **bounded 0-indexed offset pagination** for UI table and list views, with cursor-based pagination reserved for bulk export operations:

- **Page Index (`page`)**: 0-indexed. Defaults to `0`. Max limit `500` (deep pagination protection).
- **Page Size (`size`)**: Bounded integer. Defaults to `20`. Max limit `50`. Values exceeding 50 are automatically clamped to 50.
- **Deep Pagination Ceiling**: Queries requesting `page * size > 10,000` are rejected with HTTP 400 (`DEEP_PAGINATION_EXCEEDED`) to prevent OpenSearch `max_result_window` memory exhaustion.

---

## 2. Sorting Allowlist Conventions

To prevent SQL injection or un-indexed field sort performance degradation, only explicitly allowlisted sort keys are accepted:

| Domain | Sort Key | Field Mapped | Direction |
| :--- | :--- | :--- | :--- |
| **All** | `relevance` (Default) | `_score` / `relevanceScore` | Descending |
| **Jobs** | `date_desc` | `createdAt` | Descending |
| **Jobs** | `date_asc` | `createdAt` | Ascending |
| **Jobs** | `salary_desc` | `salaryMax` | Descending |
| **Jobs** | `salary_asc` | `salaryMin` | Ascending |
| **Companies** | `name_asc` | `name.keyword` | Ascending |
| **Companies** | `jobs_count` | `activeJobsCount` | Descending |
| **Candidates** | `experience_desc` | `yearsOfExperience` | Descending |

*Any sort key outside the domain allowlist automatically falls back to `relevance` without erroring.*

---

## 3. Filtering Allowlist Conventions

1. **Exact-Match Filters**:
   - `workMode` (`REMOTE`, `HYBRID`, `ON_SITE`)
   - `employmentType` (`FULL_TIME`, `PART_TIME`, `CONTRACT`, `INTERNSHIP`)
   - `experienceLevel` (`ENTRY`, `MID`, `SENIOR`, `LEAD`, `EXECUTIVE`)
2. **Range Filters**:
   - `salaryMin` / `salaryMax`
   - `minExperience`
3. **Multi-Value Skill Filters**:
   - Split by comma (`,`), trimmed, and matched with boolean `OR` or `AND` depending on search mode.
4. **Tenant Filters**:
   - `companyId`: Filtered on database / index level. Candidates belonging to company X are strictly scoped by recruiter tenancy.

