# Module 12: Backfill Eligibility Rules

## 1. Overview
Not every record in the historical database is eligible for active search indexing. Historical backfill applies deterministic eligibility screening to filter out soft-deleted, withdrawn, unverified, or private records, and assigns proper visibility classifications (`PUBLIC`, `COMPANY_INTERNAL`, `DELETED`).

## 2. Domain Eligibility Matrix

### 2.1 Candidate Profiles (`IndexFamily.CANDIDATE`)
* **Authoritative Table**: `search_candidate_projections`
* **Eligibility Rule**:
  - `record != null && record.getId() != null && record.getUserId() != null`
  - `fullName != null && !fullName.isBlank()`
  - `searchable == true && publicProfile == true`
* **Ineligible Handling**:
  - Candidates with `searchable == false` or `publicProfile == false` have explicitly restricted discovery; they are skipped from public search backfill and logged in `skippedCount`.

### 2.2 Job Requisitions (`IndexFamily.JOB`)
* **Authoritative Table**: `search_job_projections`
* **Eligibility Rule**:
  - `record != null && record.getId() != null`
  - `title != null && !title.isBlank()`
  - `status NOT IN ('DELETED', 'ARCHIVED', 'WITHDRAWN')`
* **Visibility Mapping**:
  - `ACTIVE`, `PUBLISHED` -> `SearchVisibility.PUBLIC`
  - `DRAFT`, `PENDING_APPROVAL`, `PAUSED`, `CLOSED`, `EXPIRED` -> `SearchVisibility.COMPANY_INTERNAL`
* **Ineligible Handling**:
  - Soft-deleted or archived jobs are excluded from initial backfill extraction to prevent index bloat.

### 2.3 Companies & Organizations (`IndexFamily.COMPANY`)
* **Authoritative Table**: `search_company_projections`
* **Eligibility Rule**:
  - `record != null && record.getId() != null`
  - `name != null && !name.isBlank()`
  - `status NOT IN ('DELETED', 'ARCHIVED')`
* **Visibility Mapping**:
  - `ACTIVE` and `verified == true` -> `SearchVisibility.PUBLIC`
  - `ACTIVE` and `verified == false` (or pending) -> `SearchVisibility.COMPANY_INTERNAL`

### 2.4 Recruitment Documents (`IndexFamily.DOCUMENT`)
* **Authoritative Table**: `search_document_projections`
* **Eligibility Rule**:
  - `record != null && record.getId() != null`
  - `title != null && !title.isBlank()`
  - `isActive == true`
* **Visibility Mapping**:
  - `isPublic == true` and `verificationStatus == 'VERIFIED'` -> `SearchVisibility.PUBLIC`
  - Otherwise -> `SearchVisibility.COMPANY_INTERNAL`
* **Ineligible Handling**:
  - Soft-deleted or inactive documents (`isActive == false`) are skipped.

## 3. Metrics Tracking
Every evaluated record increments one of three mutually exclusive counters in the execution report:
1. `eligibleCount`: Passed screening and queued for bulk indexing.
2. `skippedCount`: Failed eligibility filter (private, archived, deleted, or incomplete).
3. `failedCount`: Threw an unexpected runtime or serialization exception during evaluation.

