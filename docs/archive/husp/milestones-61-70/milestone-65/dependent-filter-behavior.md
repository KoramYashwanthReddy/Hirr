# Module 65 — Dependent Filter Behavior

## 1. Domain-Dependent Filter Attributes
Filter availability is governed by the active search domain:
- When searching `JOB`: Requisition status, work mode, employment type, salary range, and experience filters are exposed.
- When searching `CANDIDATE`: Candidate status, headline, notice period, and expected compensation filters are exposed.
- When searching `COMPANY`: Industry sector, employee headcount tier (`sizeRange`), and verified badge filters are exposed.
- When searching `DOCUMENT`: Document category and upload date filters are exposed.

## 2. Parent-Child Filter Dependencies
Where filter values depend on higher-level criteria (e.g., specific departments or roles within a selected company), the registry exposes `parentField` metadata. When a parent field condition is cleared, any invalid child criteria are highlighted or reset automatically.

## 3. Graceful Fallback
When a user switches domains (e.g., from `JOB` to `COMPANY`), domain-incompatible filter rules are pruned from the active query state to prevent invalid field execution in the newly selected domain.

