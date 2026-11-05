# HUSP Module 31 — Benchmark Execution & Administrative API

## 1. Execution Architecture

The benchmark execution flow is driven by `SearchRelevanceBenchmarkEngine` and exposed to authorized administrators through `SearchRelevanceBenchmarkAdminController`.

### Administrative Endpoints
All endpoints are located under `/api/v1/search/admin/ranking/benchmark/**` and strictly require `ROLE_ADMIN`, `ROLE_SUPERADMIN`, or `ROLE_SUPER_ADMIN`.

#### 1. POST `/api/v1/search/admin/ranking/benchmark/run`
Triggers an immediate evaluation run using the canonical `HUSP_EVAL_DATASET_V1` dataset.
- **Request Headers**:
  `Authorization: Bearer <ADMIN_OR_SUPERADMIN_JWT>`
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "Relevance benchmark executed successfully",
  "data": {
    "datasetVersion": "HUSP_EVAL_DATASET_V1",
    "timestamp": "2026-11-02T02:00:00Z",
    "executionMode": "DETERMINISTIC_SYNTHETIC_EVALUATION",
    "totalQueriesEvaluated": 10,
    "meanPrecisionAt3": 0.933,
    "meanPrecisionAt5": 0.600,
    "meanRecallAt3": 0.933,
    "meanRecallAt5": 1.000,
    "meanReciprocalRank": 1.000,
    "meanNdcgAt3": 0.975,
    "meanNdcgAt5": 0.975,
    "meanDuplicateRate": 0.0,
    "allExpectationsMet": true,
    "failedQueryIds": [],
    "configurationSummary": "Active version=1",
    "domainSummaries": {
      "CANDIDATE": {
        "domainCode": "CANDIDATE",
        "evaluatedQueryCount": 2,
        "meanReciprocalRank": 1.0,
        "meanNdcgAt3": 0.985,
        "domainExpectationsMet": true
      },
      "JOB": {
        "domainCode": "JOB",
        "evaluatedQueryCount": 2,
        "meanReciprocalRank": 1.0,
        "meanNdcgAt3": 1.0,
        "domainExpectationsMet": true
      },
      "COMPANY": {
        "domainCode": "COMPANY",
        "evaluatedQueryCount": 2,
        "meanReciprocalRank": 1.0,
        "meanNdcgAt3": 1.0,
        "domainExpectationsMet": true
      },
      "DOCUMENT": {
        "domainCode": "DOCUMENT",
        "evaluatedQueryCount": 2,
        "meanReciprocalRank": 1.0,
        "meanNdcgAt3": 0.965,
        "domainExpectationsMet": true
      },
      "CROSS_DOMAIN": {
        "domainCode": "CROSS_DOMAIN",
        "evaluatedQueryCount": 2,
        "meanReciprocalRank": 1.0,
        "meanNdcgAt3": 0.925,
        "domainExpectationsMet": true
      }
    }
  }
}
```

#### 2. GET `/api/v1/search/admin/ranking/benchmark/latest`
Returns the most recently cached evaluation report. If no report has been run since startup, automatically triggers an evaluation run and caches the result.
- **Request Headers**:
  `Authorization: Bearer <ADMIN_OR_SUPERADMIN_JWT>`
- **Response**: `200 OK`

