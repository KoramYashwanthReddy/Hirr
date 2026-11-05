# HUSP Module 78 — API Specification

## REST API Endpoints, Request/Response DTOs, and Audit Contracts

### 1. Base URL & Security Overview

- **Base URL**: `/api/v1/search/zero-result-recovery`
- **Security**: Authenticated session or Bearer token (`UserPrincipal` in monolith, `SearchPrincipal` in microservice).
- **Format**: JSON (`application/json`).
- **Response Wrapper**: `ApiResponse<T>` with standard status, message, and data payloads.

---

### 2. Endpoints Summary

| Method | Endpoint | Description | Request Payload | Response Payload |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/analyze` | Analyzes unsuccessful search outcome and returns recommendations. | `RecoveryAnalysisRequest` | `ApiResponse<RecoveryAnalysisResponse>` |
| `POST` | `/preview` | Generates a condition diff comparing original vs proposed queries. | `RecoveryPreviewRequest` | `ApiResponse<RecoveryPreviewResponse>` |
| `POST` | `/record-action` | Records recruiter application of a recommendation for audit tracking. | `RecordRecoveryActionRequest` | `ApiResponse<Void>` |
| `GET` | `/config` | Returns recovery thresholds, max recommendations, and enabled strategies. | None | `ApiResponse<ZeroResultRecoveryConfig>` |

---

### 3. Endpoint Specifications

#### A. Analyze Unsuccessful Search: `POST /api/v1/search/zero-result-recovery/analyze`
```json
// Request
{
  "query": "Java AND Kubernetes",
  "domain": "CANDIDATE",
  "totalResults": 0,
  "isError": false,
  "activeFilters": {
    "location": "Hyderabad",
    "minExp": 10
  },
  "lowResultThreshold": 3
}

// Response
{
  "success": true,
  "message": "Search recovery analysis completed successfully",
  "data": {
    "originalQuery": "Java AND Kubernetes",
    "domain": "CANDIDATE",
    "totalResults": 0,
    "classification": "ZERO_RESULTS",
    "isRecoveryAvailable": true,
    "recommendations": [
      {
        "recommendationId": "rec_loc_broaden",
        "category": "LOCATION_EXPANSION",
        "title": "Expand Location to Regional Scope (Telangana, India)",
        "description": "Expand search from city (Hyderabad) to broader administrative region (Telangana, India).",
        "originalCondition": "location: Hyderabad",
        "proposedCondition": "location: Telangana, India",
        "proposedQuery": "Java AND Kubernetes",
        "proposedFilters": { "location": "Telangana, India" },
        "rationale": "Candidates in adjacent suburbs or commuting distance will be included.",
        "priority": 3,
        "estimatedImpact": "Expands geographic coverage to regional talent pool"
      }
    ],
    "totalRecommendations": 1,
    "explanation": "No results matched your search criteria. Review suggested keyword, skill, and location alternatives.",
    "analysisDurationMs": 2
  }
}
```

#### B. Preview Alternative Query: `POST /api/v1/search/zero-result-recovery/preview`
```json
// Request
{
  "originalQuery": "Java Developer",
  "proposedQuery": "\"Java Engineer\"",
  "originalFilters": { "location": "Bengaluru" },
  "proposedFilters": { "location": "Karnataka, India" }
}

// Response
{
  "success": true,
  "message": "Alternative query preview generated successfully",
  "data": {
    "originalQuery": "Java Developer",
    "proposedQuery": "\"Java Engineer\"",
    "diffs": [ ... ],
    "unchangedConditionsCount": 0,
    "changedConditionsCount": 2,
    "safeToExecute": true
  }
}
```

