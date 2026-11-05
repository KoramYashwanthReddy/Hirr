# HUSP Module 32 — API Contract Specification

## 1. Endpoint Overview
- **HTTP Method:** `GET`
- **Path:** `/api/v1/search/autocomplete`
- **Authentication:** Optional (Permitted for anonymous public users; authenticated JWT callers receive enhanced role-based domains and tenant-scoped suggestions).
- **Consumes:** None (`application/x-www-form-urlencoded` / Query String)
- **Produces:** `application/json`

## 2. Request Parameters

| Parameter | Type | Required | Default | Validation Rules / Constraints |
| :--- | :--- | :--- | :--- | :--- |
| `q` | `String` | Optional* | None | Primary query parameter. Length must be $\le 100$ characters. |
| `query` | `String` | Optional* | None | Alias for `q`. Treated identically if `q` is absent. |
| `domain` | `String` | Optional | `null` (multi-domain) | Must be an approved domain code: `job`, `company`, `candidate`, `document`, `content`. Returns `400 VALIDATION_ERROR` if unsupported. |
| `limit` | `Integer` | Optional | `10` | Bounded between `1` and `25`. Returns `400 VALIDATION_ERROR` if out of bounds. |

*\* Note: Either `q` or `query` should be provided. If both are null/blank or normalized query length is $< 2$ characters, returns HTTP 200 with an empty suggestions array immediately without querying backend storage.*

## 3. Response Schema (`ApiResponse<AutocompleteResponse>`)

### 200 OK — Successful Multi-Domain Autocomplete
```json
{
  "success": true,
  "code": "SUCCESS",
  "message": "Autocomplete suggestions retrieved successfully",
  "data": {
    "query": "soft",
    "normalizedQuery": "soft",
    "totalSuggestions": 2,
    "suggestions": [
      {
        "id": "101",
        "canonicalId": "job:101",
        "domain": "job",
        "label": "Software Engineer",
        "secondaryLabel": "Apex Cloud Systems",
        "navigationPath": "/jobs/101",
        "matchType": "EXACT_PREFIX",
        "score": 40.588
      },
      {
        "id": "102",
        "canonicalId": "job:102",
        "domain": "job",
        "label": "Lead Software Architect",
        "secondaryLabel": "Apex Cloud Systems",
        "navigationPath": "/jobs/102",
        "matchType": "TOKEN_PREFIX",
        "score": 20.217
      }
    ],
    "queriedDomains": [
      "job",
      "company"
    ],
    "executionTimeMs": 6
  }
}
```

### 200 OK — Short Query Fast Exit (< 2 Characters)
```json
{
  "success": true,
  "code": "SUCCESS",
  "message": "Autocomplete suggestions retrieved successfully",
  "data": {
    "query": "s",
    "normalizedQuery": "s",
    "totalSuggestions": 0,
    "suggestions": [],
    "queriedDomains": [],
    "executionTimeMs": 0
  }
}
```

### 400 Bad Request — Validation Error
```json
{
  "success": false,
  "code": "VALIDATION_ERROR",
  "message": "Validation failed: limit: Suggestion limit must be between 1 and 25",
  "data": {
    "limit": "Suggestion limit must be between 1 and 25"
  }
}
```

### 403 Forbidden — Unauthorized Domain Access
```json
{
  "success": false,
  "code": "ACCESS_DENIED",
  "message": "Access denied: insufficient permissions to access search domain"
}
```

