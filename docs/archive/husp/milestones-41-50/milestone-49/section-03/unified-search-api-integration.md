# Hirr Unified Search Platform (HUSP) — Module 49: Unified Search API Integration

## 1. Overview
The Unified Search API (`POST /api/v1/search`) acts as the single, strongly-typed multi-domain ingress boundary for all complex search operations across HirrApp. It coordinates entity allowlisting, structural filter validation, server-side tenant injection, relevance ranking, result diversification, and resilience safeguards.

---

## 2. API Contract Specification

### 2.1 Endpoint
`POST /api/v1/search`

### 2.2 Headers
- `Content-Type: application/json`
- `Authorization: Bearer <jwt-token>` (Optional for public job/company queries; required for privileged domains and tenant-scoped queries)

### 2.3 Request Payload (`UnifiedSearchRequest`)
```json
{
  "query": "Senior Distributed Systems Engineer",
  "entityTypes": ["job", "company"],
  "filters": [
    {
      "field": "location",
      "operator": "EQUALS",
      "values": ["San Francisco, CA"]
    },
    {
      "field": "experienceLevel",
      "operator": "EQUALS",
      "values": ["Senior", "Lead"]
    }
  ],
  "sort": {
    "field": "relevance",
    "direction": "DESC"
  },
  "page": 0,
  "size": 20
}
```

### 2.4 Response Payload (`ApiResponse<UnifiedSearchResponse>`)
```json
{
  "success": true,
  "message": "Search results retrieved successfully",
  "data": {
    "query": "Senior Distributed Systems Engineer",
    "totalCount": 42,
    "page": 0,
    "size": 20,
    "executionStatus": "SUCCESS",
    "partialResults": false,
    "tookMs": 14,
    "domainOutcomes": {
      "job": "SUCCESS",
      "company": "SUCCESS"
    },
    "results": [
      {
        "id": "job_1001",
        "entityType": "JOB",
        "entityId": 1001,
        "title": "Senior Distributed Systems Engineer",
        "subtitle": "Cloud Infrastructure",
        "primaryText": "Lead the development of low-latency distributed search clusters...",
        "score": 0.942,
        "tenantId": 10,
        "highlightedSnippets": {
          "title": "Senior <mark>Distributed Systems Engineer</mark>"
        }
      }
    ],
    "facets": {
      "locations": [
        { "value": "San Francisco, CA", "count": 28 },
        { "value": "Remote", "count": 14 }
      ]
    }
  }
}
```

---

## 3. Request Validation & Normalization Pipeline

```
Raw Request ──> [UnifiedSearchRequestValidator]
                     │
                     ├─> Query Sanitization (Strip XSS, Lucene injections, unescaped syntax)
                     ├─> Domain Permissibility Check (Entity allowlist vs SearchPrincipal)
                     ├─> Filter Allowlist Validation (Rejects unauthorized/unsafe fields)
                     ├─> Sort Allowlist Validation (relevance, date, score, salary)
                     ├─> Server-Side Tenant Context Enforcement (Overrides client tenant IDs)
                     │
                     ▼
             [ValidatedSearchCriteria]
```

1. **Query Sanitization**: Strips dangerous script tags and malformed regex constructs while preserving quoted phrases and standard search keywords.
2. **Domain Permission Enforcement**: Unauthenticated callers attempting to query `CANDIDATE` or `DOCUMENT` domains are immediately rejected with HTTP 403 Forbidden.
3. **Filter Allowlists**: Only fields registered in the canonical registry (e.g. `location`, `workMode`, `employmentType`, `experienceLevel`, `skills`, `department`) are allowed; arbitrary SQL/database injection fields return HTTP 400 Bad Request.
4. **Tenant Isolation**: If a caller belongs to Tenant A (`companyId = 10`), the server injects `tenantId = 10` into the validated criteria, strictly discarding any client-provided tenant override parameters.

