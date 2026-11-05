# HUSP Module 67 — Evaluation Freshness and Recalculation

## 1. Overview

Candidate profiles and job requisitions are dynamic entities. A candidate may complete a new degree, earn an industry certification, or update their employment end date. Similarly, hiring managers may amend minimum experience thresholds or add a required certification to an active requisition.

This document details how Module 67 ensures freshness, handles cache invalidation, and processes recalculation events across the HUSP ecosystem.

---

## 2. Event-Driven Cache Invalidation & Sync

Candidate eligibility is computed deterministically in real time on demand. However, projection indices and pre-aggregated search facets require timely synchronization when source records change.

```
Candidate Profile Service
       │
       ▼ (Kafka / Event Bus: "CANDIDATE_PROFILE_UPDATED")
 Search Projection Consumer
       │
       ├─► Recalculate Pre-Aggregated Experience (`EmploymentIntervalMerger`)
       ├─► Normalize Highest Degree (`QualificationTaxonomyRegistry`)
       ├─► Update PostgreSQL `search_candidate_projections`
       │
       ▼
 OpenSearch Derived Index (`candidates`) Sync
```

### 2.1 Trigger Events
1. **`CANDIDATE_EMPLOYMENT_UPDATED`**:
   - Triggers re-computation of total non-overlapping months.
   - Updates `total_experience_months` in candidate search projection.
2. **`CANDIDATE_EDUCATION_UPDATED`**:
   - Triggers re-computation of `highest_degree_level` using `QualificationTaxonomyRegistry`.
3. **`CANDIDATE_CERTIFICATION_ADDED` / `EXPIRED`**:
   - Updates the list of active verified certification tokens.
4. **`JOB_REQUISITION_MODIFIED`**:
   - When minimum qualifications or required certifications are updated, any cached batch evaluation responses for that requisition are invalidated.

---

## 3. Dynamic Reference Date Handling

A common vulnerability in legacy recruitment platforms is stale date evaluation (e.g., calculating years of experience using hardcoded calendar years or stale snapshots).

Module 67 guarantees temporal accuracy:
* **Current Employment Windows**: When an employment record has `current = true` or `endDate = null`, the duration is calculated from `startDate` to the exact `evaluationDate` specified in the request (defaulting to the current UTC date `LocalDate.now(ZoneOffset.UTC)`).
* **Certification Expiration**: Certifications are compared against `evaluationDate`. If a certification expired yesterday, it is immediately marked `EXPIRED` and fails mandatory active requirements.
* **Reproducible Historical Audits**: For compliance audits or historical candidate evaluation reviews, the API allows passing an explicit `evaluationDate` (e.g., the date an application was submitted). The engine reconstructs the exact candidate eligibility as it existed on that date.

---

## 4. Performance SLA for Recalculation

* **Single Evaluation Latency**: < 5 ms for fully populated candidate profile (up to 20 employment periods and 10 certifications).
* **Batch Evaluation (100 Candidates)**: < 150 ms total server-side execution time.
* **Memory Footprint**: Pure, stateless function execution in `CandidateEligibilityEngine` produces zero retained heap objects beyond the transient response DTO.

