# HUSP Module 67 — Search and Ranking Integration

## 1. Overview and Architectural Context

HirrApp Unified Search Platform (HUSP) incorporates candidate experience, educational qualifications, and statutory eligibility into candidate search and multi-criteria ranking pipelines.
Prior to Module 67, candidate ranking was governed by:
* Text relevance and BM25 matching (Modules 18, 22)
* Geo-spatial and location radius scoring (Module 23)
* OpenSearch derived index filtering (Module 25)
* Multi-criteria scoring and rank fusion (Modules 26, 30)
* Deterministic recruitment skill matching (Module 66)

Module 67 introduces a deterministic candidate eligibility layer that interfaces cleanly with this ranking topology without disrupting existing index schemas or introducing non-linear dependencies.

---

## 2. Decoupled Pipeline Architecture

Candidate eligibility evaluation is intentionally decoupled into two operational modes:

```
[ Ingestion & Index Pipeline ]
 Candidate Profile (PostgreSQL) ──► Search Projection Event ──► search_candidate_projections (PG)
                                                                │
                                                                ▼
                                                       OpenSearch Candidate Index
                                                       (Filtered by fast range/terms)

[ Query Time Ranking & Inspection ]
 Search Query ──► OpenSearch Candidate Query (BM25 + Fast Range Filters)
                        │
                        ▼ (Top-K Candidate IDs)
             Multi-Criteria Rank Fusion
                        │
                        ├─► Module 66: Recruitment Skill Matching (Score: 0.0 - 100.0)
                        │
                        ├─► Module 67: Eligibility Evaluation Engine (Status & Strict Flags)
                        │
                        ▼
             Combined Candidate Evaluation DTO & UX Presentation
```

### 2.1 Fast-Path Screening (Pre-Filter Layer)
In OpenSearch (`search_candidate_projections` / OpenSearch index), candidate documents retain pre-aggregated coarse attributes:
* `total_experience_months` (Derived using `EmploymentIntervalMerger`)
* `highest_degree_level` (Normalized via `QualificationTaxonomyRegistry`)
* `verified_certifications` (String array of normalized certification codes)
* `work_authorization_status` (Enum string)

At query time, when recruiters execute filtered searches (e.g., "Min 3 years experience, Bachelors degree"), OpenSearch executes standard Lucene numeric range and term filters to select the candidate candidate pool.

### 2.2 Deep Evaluation Layer (Post-Filter Ranker)
For candidates returned in top-N result sets or inspected individually in candidate cards / ATS pipelines, the `CandidateEligibilityEngine` evaluates the full candidate history against explicit requisition rules:
* Overlapping employment deduplication
* Title & responsibility domain relevance matching
* Academic field-of-study equivalence verification
* Certification active expiration validation
* Work mode and location compatibility

---

## 3. Disaggregation of Relevance vs. Eligibility

A critical architectural rule of HUSP Module 67 is that **Relevance Score (Module 66 / BM25)** and **Eligibility Status (Module 67)** are kept strictly disaggregated:

| Dimension | Measured By | Scale | Failure Behavior |
| :--- | :--- | :--- | :--- |
| **Skill Relevance** | Module 66 Engine | 0.0 to 100.0 | Low score ranks lower; candidate remains visible |
| **Eligibility** | Module 67 Engine | Discrete Status (`ELIGIBLE`, `INELIGIBLE`, etc.) | Mandatory failure marks `INELIGIBLE`; candidate flagged or filtered |

A candidate possessing a 98% skill match for a Principal Architect role who lacks mandatory regulatory licensure or work authorization must NOT have their skill score mathematically degraded into an obscure number (e.g. 45%). Instead:
1. `skillScore` = 98.0 (indicating world-class skill relevance)
2. `eligibilityStatus` = `INELIGIBLE` (indicating failure of mandatory statutory requirement)
3. `rejectionReasons` = `["Mandatory certification 'STATE_P_ENG' is missing or expired"]`

This gives recruiters complete transparency: they can understand whether a candidate is technically qualified but ineligible, or vice versa.

---

## 4. Multi-Criteria Rank Ordering with Eligibility

When batch evaluating candidates for a specific job requisition, candidates are ranked using lexicographical multi-tier ordering:

1. **Eligibility Tier (Primary Sorting Key)**:
   - Priority 1: `ELIGIBLE`
   - Priority 2: `POTENTIALLY_ELIGIBLE`
   - Priority 3: `INSUFFICIENT_INFORMATION`
   - Priority 4: `NOT_EVALUATED`
   - Priority 5: `INELIGIBLE` (placed at bottom or excluded if `excludeIneligible=true`)

2. **Skill Match Score (Secondary Sorting Key)**:
   - Ordered descending by Module 66 composite score (0.0 - 100.0).

3. **Experience Delta (Tertiary Sorting Key)**:
   - Proximity of relevant experience months to ideal requisition target.

4. **Creation / Profile Freshness Date (Tie-Breaker)**.

---

## 5. Integration with Unified Search APIs

Module 67 adds direct endpoints that integrate into HUSP search workflows:
* `/api/v1/search/eligibility/evaluate`: Inspect single candidate eligibility against a job requisition.
* `/api/v1/search/eligibility/batch`: Screen and rank up to 100 candidates in a single requisition search result set.
* `/api/v1/search/eligibility/combined`: Execute combined Module 66 + Module 67 evaluation in one round-trip for ATS candidate review.

