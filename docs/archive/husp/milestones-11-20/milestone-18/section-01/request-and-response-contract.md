# Module 18 — Request and Response Contract

## 1. Unified Search Request Contract (`UnifiedSearchRequest`)

### 1.1 Endpoint
`POST /api/v1/search`  
`Content-Type: application/json`

### 1.2 Request Payload Schema
```json
{
  "query": "Senior Java Engineer",
  "entityTypes": ["job", "company"],
  "filters": [
    {
      "field": "workMode",
      "operator": "EQ",
      "value": "REMOTE"
    },
    {
      "field": "salaryMin",
      "operator": "GTE",
      "value": 140000
    }
  ],
  "page": 0,
  "size": 10,
  "sort": "relevance"
}
```

### 1.3 Request Fields
| Field | Type | Required | Default | Constraints |
| :--- | :--- | :--- | :--- | :--- |
| `query` | `string` | Yes | — | Non-blank, 1..200 characters after normalization; control chars stripped; raw OpenSearch DSL tokens rejected |
| `entityTypes` | `array<string>` | No | `["job", "company"]` (or `["job", "company", "candidate"]` for authorized recruiters/admins) | Max 5 items; each resolved via `SearchEntityRegistry` (`job`, `candidate`, `company`, `document`, `content`) |
| `filters` | `array<SearchFilterCriterion>` | No | `[]` | Max 15 items; each field validated against server-side `filterableFields` allowlists |
| `page` | `integer` | No | `0` | `0 <= page <= 500` |
| `size` | `integer` | No | `10` | `1 <= size <= 50` |
| `sort` | `string` | No | `"relevance"` | Validated against server-side `sortableFields` allowlists (`relevance`, `publishedAt`, `createdAt`, `updatedAt`, `salaryMax`, `salaryMin`, `title`, `name`, `totalExperienceYears`) |
| `tenantId` | `number` | No | — | Ignored/forbidden as an override. If supplied and different from `SearchPrincipal.companyId` (or supplied by anonymous/candidate), rejected with HTTP `403 Forbidden` |

### 1.4 Filter Criterion Contract (`SearchFilterCriterion`)
| Field | Type | Required | Constraints |
| :--- | :--- | :--- | :--- |
| `field` | `string` | Yes | Must belong to the server-side `filterableFields` allowlist of at least one requested entity type |
| `operator` | `SearchFilterOperator` | No (defaults to `EQ`) | One of `EQ`, `IN`, `GTE`, `LTE` |
| `value` | `scalar \| array<scalar>` | Yes | Non-null; nested JSON objects (`Map`) rejected; `IN` requires a non-empty list (max 25 items); `GTE`/`LTE` require numeric or ISO string values |

Any unrecognized JSON property at either the top level of `UnifiedSearchRequest` or inside `SearchFilterCriterion` is captured via `@JsonAnySetter` and rejected with HTTP `400 Bad Request` (`VALIDATION_ERROR`).

---

## 2. Unified Search Response Contract (`UnifiedSearchResponse`)

### 2.1 Response Payload Schema (HTTP `200 OK`)
```json
{
  "correlationId": "req-m18-trace-001",
  "query": "Senior Java Engineer",
  "requestedEntityTypes": ["job", "company"],
  "executionStatus": "SUCCESS",
  "totalCount": 2,
  "page": 0,
  "size": 10,
  "sort": "relevance",
  "appliedFilters": {
    "workMode": "REMOTE",
    "salaryMin": 140000
  },
  "categories": {
    "jobs": {
      "category": "jobs",
      "total": 1,
      "page": 0,
      "size": 10,
      "items": [
        {
          "id": 101,
          "title": "Senior Java Backend Engineer",
          "company": "Acme Corp",
          "location": "Remote"
        }
      ],
      "facets": {}
    },
    "companies": {
      "category": "companies",
      "total": 1,
      "page": 0,
      "size": 10,
      "items": [
        {
          "id": 10,
          "name": "Acme Corp",
          "industry": "Technology"
        }
      ],
      "facets": {}
    }
  }
}
```

### 2.2 Honest Execution Semantics
- `UnifiedSearchExecutionPort` never fabricates results.
- If a caller requests an entity type whose retrieval engine is not yet wired (`DOCUMENT`, `RECRUITMENT_CONTENT` — pending Module 20) or if the search execution adapter is unavailable, `SearchExecutionUnavailableException` is thrown and translated to HTTP `503 Service Unavailable` (`SEARCH_EXECUTION_UNAVAILABLE`).

