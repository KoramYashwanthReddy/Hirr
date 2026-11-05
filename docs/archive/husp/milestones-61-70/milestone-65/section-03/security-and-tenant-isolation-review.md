# Module 65 — Security and Tenant Isolation Review

## 1. Multi-Tenant Isolation
- In accordance with HUSP core principles, every dynamic filter execution enforces strict tenant-level isolation for tenant-scoped indices (`job`, `document`).
- Requisitions, candidate evaluations, and recruitment documents belonging to other tenants cannot be discovered, counted in facets, or leaked via boolean injection.

## 2. Role-Based Field Masking
- The metadata registry defines `requiresRecruiterOrAdmin` on privileged fields:
  - `salaryMin` and `salaryMax` (Job requisitions)
  - `salaryExpectation` (Candidate compensation)
  - `noticePeriod` (Candidate notice timeline)
  - `candidateStatus` (Internal pipeline stage)
- These fields are stripped from discovery responses for candidate and public users.
- Submissions attempting to filter by privileged fields without authorized credentials fail validation at the service boundary.

## 3. AST Injection & Sanitization
- Clients cannot supply arbitrary OpenSearch JSON queries.
- Filter conditions compile strictly through `DynamicFilterCompositionEngine` into validated AST nodes via `BooleanSearchService.parseToAst(...)`.
- String inputs are quoted and sanitized against Lucene escape sequences.

