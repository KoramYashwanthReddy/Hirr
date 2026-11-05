# Module 56 — Analytics Aggregation and Reporting

## 1. Reporting Architecture
Search analytics reports provide aggregated summaries of search behavior rather than individual user event streams.

### Endpoints:
- `GET /api/v1/search/analytics/summary`:
  - Returns tenant-scoped aggregated summary report for the calling company.
  - Required Role: `RECRUITER`, `COMPANY_ADMIN`, `ADMIN`, or `SUPERADMIN`.
  - Enforces `tenantId` strict isolation.
- `GET /api/v1/search/analytics/platform-summary`:
  - Returns platform-wide aggregate summary across all tenants.
  - Required Role: `ADMIN` or `SUPERADMIN`.

---

## 2. Aggregation Logic & DTO Structure (`SearchAnalyticsSummaryReport`)
- `totalSearches`: Total number of search executions.
- `zeroResultCount` & `zeroResultRate`: Volume and percentage of searches returning 0 hits.
- `refinementCount` & `refinementRate`: Volume and percentage of searches that were refinements.
- `resultInteractionCount` & `interactionRate`: Volume and percentage of searches where a result was selected.
- `averageLatencyMs`: Mean round-trip latency.
- `searchesByDomain`: Map of search volume grouped by domain (`job`, `candidate`, `company`).
- `searchesByRole`: Map of search volume grouped by role (`RECRUITER`, `CANDIDATE`, `ADMIN`).
- `feedbackDistribution`: Map of explicit feedback counts grouped by `SearchFeedbackCategory`.
- `privacyNotice`: Explicit disclosure that no raw queries, candidate PII, or resumes are stored.

