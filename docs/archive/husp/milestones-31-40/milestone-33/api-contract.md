# Module 33 — API Contract Specification

## 1. Overview
Module 33 exposes four primary REST endpoints on `GlobalSearchController` under `/api/v1/search/`:
1. `GET /api/v1/search/recent` — Fetch authenticated user's recent search history.
2. `DELETE /api/v1/search/recent/{id}` — Delete a single history entry belonging to the authenticated user.
3. `DELETE /api/v1/search/recent` — Clear all search history for the authenticated user.
4. `GET /api/v1/search/popular` — Fetch trending/popular searches (privacy-screened).
5. `GET /api/v1/search/query-suggestions` — Fetch blended query suggestions (recent + popular).

---

## 2. Endpoint Definitions

### 2.1 Get Recent Searches
- **Path**: `GET /api/v1/search/recent`
- **Authentication**: Required (`Bearer <JWT>`)
- **Query Parameters**:
  - `limit` (optional, integer, default: 10, max: 20): Number of entries to retrieve.
- **Response**: `200 OK`
```json
[
  {
    "id": 101,
    "userId": "usr_9981",
    "tenantId": "tenant-corp-1",
    "query": "Staff Site Reliability Engineer",
    "category": "JOB",
    "createdAt": "2026-11-02T02:30:00Z"
  }
]
```
- **Error Responses**:
  - `401 / 403 Forbidden`: Unauthenticated request.

---

### 2.2 Delete Single History Item
- **Path**: `DELETE /api/v1/search/recent/{id}`
- **Authentication**: Required (`Bearer <JWT>`)
- **Path Parameters**:
  - `id` (required, long): History item ID.
- **Response**: `204 No Content`
- **Error Responses**:
  - `401 / 403 Forbidden`: Unauthenticated request.
  - `404 Not Found`: Item does not exist OR item belongs to another user (anti-leakage design).

---

### 2.3 Clear Recent Searches
- **Path**: `DELETE /api/v1/search/recent`
- **Authentication**: Required (`Bearer <JWT>`)
- **Response**: `204 No Content`
- **Error Responses**:
  - `401 / 403 Forbidden`: Unauthenticated request.

---

### 2.4 Get Popular Searches
- **Path**: `GET /api/v1/search/popular`
- **Authentication**: Optional (Public access allowed; authenticated users filter by their tenant)
- **Query Parameters**:
  - `limit` (optional, integer, default: 10, max: 50): Max popular queries.
  - `category` (optional, string): Optional category filter.
- **Response**: `200 OK`
```json
[
  {
    "query": "Senior Software Engineer",
    "category": "JOB",
    "rank": 1
  },
  {
    "query": "Kubernetes",
    "category": null,
    "rank": 2
  }
]
```

---

### 2.5 Get Query Suggestions
- **Path**: `GET /api/v1/search/query-suggestions`
- **Authentication**: Optional (Authenticated users receive blended recent + popular; unauthenticated receive popular only)
- **Query Parameters**:
  - `q` (required, string): Query prefix.
  - `limit` (optional, integer, default: 10, max: 20): Max suggestions returned.
- **Response**: `200 OK`
```json
{
  "query": "sof",
  "totalSuggestions": 2,
  "suggestions": [
    {
      "query": "software architect",
      "source": "RECENT",
      "category": "JOB",
      "score": 1.0
    },
    {
      "query": "software engineer",
      "source": "POPULAR",
      "category": null,
      "score": 0.5
    }
  ],
  "executionTimeMs": 3
}
```

