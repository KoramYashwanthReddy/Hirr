# Pre-Implementation Audit Report: Module 11 — Employment Timeline, Duration & Experience Intelligence

**Date:** 2026-11-06  
**System:** HirrApp Enterprise Resume Intelligence & Profile Enrichment  
**Module:** 11 — Employment Timeline, Duration & Experience Intelligence  
**Author:** Principal Software Architect, Senior Java 21 Engineer, Application Security Engineer  

---

## 1. Executive Summary

Module 11 introduces a high-precision, deterministic chronological intelligence engine that processes extracted career records (from Module 08) to calculate exact per-role durations, identify overlapping employments, detect timeline gaps between active career phases, and compute aggregate gross and distinct experience metrics without relying on heuristic guesses or non-deterministic AI models.

This pre-implementation audit analyzes:
1. Upstream dependencies (Module 08 career history extractions, Module 04 versioning & persistence, Module 02 security & ownership controls).
2. Date parsing and interval arithmetic semantics (`[startDate, endDate)` half-open intervals, calendar month counting, and precision classification).
3. Overlap detection algorithms and neutral reporting standards.
4. Overlap-aware timeline gap detection utilizing merged contiguous and overlapping intervals.
5. Aggregate experience metrics (Gross vs Distinct) and missing experience handling.
6. Schema and database persistence requirements.
7. Candidate REST API contracts and frontend integration points (strictly adhering to the 4-file frontend rule).
8. Security, access control, and tenant isolation policies.

---

## 2. Upstream Architecture & Dependency Analysis

| Module / Component | State | Integration Interface for Module 11 |
|---|---|---|
| **Module 02 (UserDocument & Security)** | Completed | Enforces document ownership, candidate authorization, and quarantine status checks. |
| **Module 04 (ResumeVersion & Persistence)** | Completed | Supplies version lineage (`resume_versions`) and parsing status (`resume_parsing_results`). |
| **Module 08 (Employment Extraction)** | Completed | Supplies `ExtractedExperienceProfileDto` / `ExtractedExperienceRecord` containing raw date ranges, parsed start/end dates, current position flags, and company/title metadata. |

### Integration Invariants:
- Module 11 **NEVER** mutates or overwrites Module 08 extracted experience records.
- If Module 08 experience extraction has not been performed for a resume version, Module 11 will automatically trigger or resolve experience extraction first.
- If no experience records exist, Module 11 records an empty profile with `TimelineOverallStatus.NO_RECORDS`.

---

## 3. Date Parsing & Interval Mathematics Specification

### 3.1 Date Precision Classification
Dates must be classified deterministically into:
- `FULL_DATE`: Specific day known (e.g. `2021-03-15`).
- `YEAR_MONTH`: Month and year known (e.g. `03/2021`, `Jan 2021`, `January 2021`, `2021-03`). Converted to the first day of that month (`2021-03-01`) for calculation purposes.
- `YEAR_ONLY`: Only year known (e.g. `2019`). Preserved with `YEAR_ONLY` precision flag. For interval calculations, mapped to `2019-01-01` to `2019-12-31` / `2020-01-01` with explicit precision warning.
- `PRESENT`: Active role ("Present", "Current", "Now", "Ongoing"). Evaluated against a calculation reference date (defaults to current date, configurable for deterministic test execution).
- `AMBIGUOUS`: Format ambiguity (e.g., `03/04/2021` where month/day ordering is ambiguous). Flagged as `AMBIGUOUS` with explanatory warning.
- `INVALID`: Unparseable text or nonsensical dates.
- `MISSING`: Field absent or blank.

### 3.2 Interval Semantics: Half-Open Intervals `[startDate, endDate)`
- Per-role duration is computed using elapsed calendar months: `(endYear - startYear) * 12 + (endMonth - startMonth)`.
- Example: `January 2021` to `December 2021` is 11 elapsed months.
- Example: `January 2021` to `January 2022` is 12 elapsed months (1 year).
- If `startDate == endDate` or duration < 1 month, duration is 0 months and displayed as `< 1 mo` or `1 mo` according to rounding policy.
- Inverted ranges (`startDate > endDate`) are marked with `TimelineCalculationStatus.INVALID_RANGE` and excluded from calculations with clear warnings.

### 3.3 Overlapping Employment Detection
Two roles $A$ and $B$ with valid intervals $[S_A, E_A)$ and $[S_B, E_B)$ overlap if and only if:
$$\max(S_A, S_B) < \min(E_A, E_B)$$
When this condition holds:
- Overlap start: $\max(S_A, S_B)$
- Overlap end: $\min(E_A, E_B)$
- Overlap duration: elapsed calendar months between overlap start and overlap end.
- Neutral explanation: e.g., *"Concurrent employment between Senior Developer at Acme Corp and Tech Lead at Beta Inc"*.

### 3.4 Overlap-Aware Timeline Gap Detection
Calculating timeline gaps cannot be performed on raw adjacent records, as candidate jobs may overlap or be unordered.
Algorithm:
1. Collect all valid intervals $[S_i, E_i)$.
2. Sort intervals chronologically by start date.
3. Merge overlapping and contiguous intervals into disjoint unified coverage intervals:
   - If interval $k$ starts before or exactly at current block's end ($S_k \le E_{\text{current}}$), merge: $E_{\text{current}} = \max(E_{\text{current}}, E_k)$.
   - Otherwise, finish current block and start a new block.
4. A gap occurs between consecutive merged blocks $B_j$ and $B_{j+1}$ if:
   $$S_{B_{j+1}} > E_{B_j}$$
   - Gap Start: $E_{B_j}$
   - Gap End: $S_{B_{j+1}}$
   - Gap duration: elapsed calendar months.
   - Identified previous role and next role associated with the boundary records.
   - Neutral explanation: *"Timeline gap of X mos between Role A at Company A and Role B at Company B"*.

### 3.5 Gross vs. Distinct Aggregate Metrics
- **Gross Duration:** Sum of all valid individual role durations: $\sum \text{duration}(R_i)$. Can exceed calendar time if overlapping roles were held.
- **Distinct Duration:** Total elapsed time covered by the union of all intervals: $\sum \text{duration}(B_j)$. Never double-counts overlapping periods.
- **Missing Experience Policy:** Missing experience must NEVER be inferred from education dates, candidate age, or job titles. If dates are missing or invalid, roles are excluded with explicit warnings.

---

## 4. Persistence & Database Design

Table: `resume_employment_timelines`
- Primary Key: `id BIGSERIAL`
- Foreign Keys:
  - `resume_version_id BIGINT NOT NULL UNIQUE REFERENCES resume_versions(id) ON DELETE CASCADE`
  - `document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE`
  - `candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE`
- Metrics:
  - `gross_duration_months INT NOT NULL DEFAULT 0`
  - `distinct_duration_months INT NOT NULL DEFAULT 0`
  - `roles_count INT NOT NULL DEFAULT 0`
  - `overlaps_count INT NOT NULL DEFAULT 0`
  - `gaps_count INT NOT NULL DEFAULT 0`
  - `excluded_roles_count INT NOT NULL DEFAULT 0`
- Detailed Data Payloads:
  - `roles_timeline_json TEXT`
  - `overlaps_json TEXT`
  - `gaps_json TEXT`
  - `warnings TEXT`
- Execution:
  - `status VARCHAR(50) NOT NULL` (`COMPLETE`, `PARTIAL`, `NO_RECORDS`, `FAILED`)
  - `duration_ms BIGINT DEFAULT 0`
  - `calculated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP`

Migration script: `src/main/resources/db/manual/V154_1__resume_intelligence_employment_timeline.sql`  
Cumulative schema: `src/main/resources/schema.sql` (appended with `^^^`).

---

## 5. REST API Endpoints

Integrated into `CandidateResumeController`:
1. `GET /api/v1/candidates/me/resumes/{id}/timeline`: Retrieve timeline intelligence for the latest version of a candidate's resume.
2. `GET /api/v1/candidates/me/resumes/{id}/versions/{versionNumber}/timeline`: Retrieve timeline intelligence for a specific version.
3. `POST /api/v1/candidates/me/resumes/{id}/timeline/calculate` (and `/me/resumes/{id}/calculate-timeline`): Trigger recalculation of employment timeline.

---

## 6. Frontend Integration Plan

Adhering strictly to the **4-file rule** in `frontend/app/user/resume-upload/`:
- `resume-upload.api.js`: Add `getResumeTimeline(docId)`, `getResumeVersionTimeline(docId, version)`, `calculateResumeTimeline(docId)`.
- `resume-upload.html`: Add `#ru-tab-timeline`, `#ru-timeline-box`, `#ru-calculate-timeline-btn`, KPI counter badges (`#ru-kpi-distinct-exp`, `#ru-kpi-timeline-gaps`).
- `resume-upload.css`: Chronological timeline lane styles, overlap callouts (yellow/amber tags), gap callouts (slate/gray neutral badges), methodology explanation card.
- `resume-upload.js`: Tab switching handling, trigger calculation handler, render function `renderExtractedTimeline(data)`.

---

## 7. Security & Quality Assurance Verification Plan

1. **Security:**
   - IDOR prevention: UserPrincipal verification against document ownership.
   - Quarantine blocking: Quarantined or rejected documents reject timeline calculation with `BadRequestException`.
   - Admin/Candidate role separation.
2. **Deterministic Quality:**
   - 100% deterministic time calculations (`java.time.LocalDate`, `YearMonth`, `ChronoUnit.MONTHS`).
   - Clock parameterization for unit test reproducibility.
3. **Automated Testing:**
   - Backend unit tests: `ResumeEmploymentTimelineEngineTest.java` (testing date parsing, precision classification, half-open duration calculation, concurrent overlaps, disjoint gaps, merged coverage).
   - Backend security & controller tests: `ResumeEmploymentTimelineSecurityTest.java`.
   - Frontend tests: `frontend/tests/resume-employment-timeline.test.mjs` verifying tab switching, API calls, and KPI badge rendering.
   - Cumulative regression across Modules 01–11.

