# HUSP Module 47 — Retrieval Correctness Results

## 1. Executive Summary

This deliverable records the empirical results of retrieval correctness, multi-attribute filtering, sorting directions, pagination stability, and zero-match handling executed by `RetrievalCorrectnessAndFilteringQualityTest`.

All scenarios executed against actual backend REST controllers (`GlobalSearchController`), JPA repository projections, and security filters.

---

## 2. Test Execution Results Matrix

| Scenario ID | Test Method | Test Intent | Expected Outcome | Observed Outcome | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **C1** | `testExactTitleRetrieval` | Exact title query `Senior Java Backend Engineer` | Retrieves ID 101 with highest relevance | ID 101 returned in position 0, status 200 OK | **PASS** |
| **C2** | `testPartialTitleRetrieval` | Partial query `Java Backend` | Retrieves both ID 101 and ID 102 | Total count = 2, IDs 101 and 102 present | **PASS** |
| **C3** | `testZeroResultQueryHandling` | Out-of-vocabulary query `Astronaut Quantum Marine Biologist 9999` | Clean empty result (0 total, 0 items) | Total count = 0, items array empty, status 200 OK | **PASS** |
| **G1** | `testFilterByLocationAndWorkMode`| Filter by `workMode=REMOTE` | Excludes hybrid/onsite jobs (102, 105) | Total count = 3 (101, 103, 104), 102 & 105 excluded | **PASS** |
| **G2** | `testCompositeMultiAttributeFiltering` | Department=Engineering, Level=SENIOR_LEVEL, SalaryMin=150000 | Only ID 101 matches all three criteria | Total count = 1, ID 101 returned | **PASS** |
| **G3** | `testSortingByRecency` | Sort by `sort=date` (postedAt DESC) | Job posted 1 day ago (103) ranks before job posted 2 days ago (101) | Position 0 has ID 103 | **PASS** |
| **G4** | `testPaginationStability` | Sequential retrieval: `page=0&size=2` and `page=1&size=2` | Page 0 and Page 1 are disjoint and contiguous | Page 0 returns 2 items, Page 1 returns 2 disjoint items | **PASS** |

---

## 3. Detailed Retrieval Observations

### 3.1 Inclusions and Exclusions
* When querying for `Senior Java Backend Engineer`, the primary target `101` was returned with full attribute fidelity. Irrelevant jobs (e.g. `104` Product Manager, `103` Cloud Architect) were strictly excluded from the result set.
* When querying for `Java Backend`, partial substring matching across title and description accurately retrieved both `101` (Senior Backend) and `102` (Software Developer - Java Backend), yielding an exact precision of 100% against the relevant set.

### 3.2 Multi-Attribute Filter Combinations
* Combining structural filters (`department = Engineering`, `experienceLevel = SENIOR_LEVEL`, `salaryMin = 150000`) successfully intersected all predicate clauses.
* While Job 102 matched `Engineering`, it was excluded because its `experienceLevel` is `MID_LEVEL` and its `salaryMin` is `120000`.
* While Job 104 matched `SENIOR_LEVEL`, it was excluded because its `department` is `Product`.
* Only Job 101 satisfied all conditions simultaneously.

### 3.3 Pagination Contiguity & Determinism
* The query across 5 seeded jobs with `page=0&size=2` returned records `[103, 101]` (ordered by recency).
* The subsequent request with `page=1&size=2` returned records `[105, 102]`.
* Intersection between Page 0 and Page 1 was empty ($\emptyset$), verifying zero duplicate records and zero skipped records across pagination boundaries.

