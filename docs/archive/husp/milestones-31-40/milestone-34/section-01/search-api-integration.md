# Module 34 — Search API Integration Specification

## 1. Overview
Module 34 integrates directly with the backend endpoints exposed by `GlobalSearchController` and `SearchAutocompleteController` in `services/hyrrapp-search-service`.

---

## 2. Integrated Endpoints & Contracts

### 2.1 Unified Search Execution
- **Endpoint**: `POST /api/v1/search` or `GET /api/v1/search`
- **Method in `search.api.js`**: `searchApi.search(params, options)`
- **Request Parameters (GET)**:
  - `q`: Search query string
  - `type` / `category`: Active domain (`ALL`, `CANDIDATE`, `JOB`, `COMPANY`, `DOCUMENT`)
  - `page`: 0-indexed page number
  - `size`: Items per page (default: 20)
  - `sort`: Sort key (`relevance`, `recent`, `title`)
  - `location`, `workMode`, `company`, `experience`: Filter constraints
- **Request Body (POST)**:
  ```json
  {
    "query": "Java Architect",
    "entityTypes": ["job"],
    "filters": [
      { "field": "location", "operator": "EQ", "value": "Bengaluru" }
    ],
    "page": 0,
    "size": 20,
    "sort": "relevance"
  }
  ```
- **Response Structure**:
  ```json
  {
    "status": 200,
    "message": "Search results retrieved successfully",
    "data": {
      "query": "Java Architect",
      "totalCount": 24,
      "page": 0,
      "size": 20,
      "partialResults": false,
      "categories": {
        "jobs": { "total": 24, "items": [...] },
        "candidates": { "total": 0, "items": [] }
      }
    }
  }
  ```

---

### 2.2 Autocomplete & Typeahead (Module 32)
- **Endpoint**: `GET /api/v1/search/autocomplete`
- **Method in `search.api.js`**: `searchApi.getAutocomplete(query, domain, limit, signal)`
- **Query Parameters**:
  - `q`: Raw query prefix
  - `domain`: Optional domain filter (`job`, `company`, `candidate`, `document`)
  - `limit`: Max items (default: 10, max: 25)
- **Response Structure**:
  ```json
  {
    "status": 200,
    "data": {
      "query": "sof",
      "totalSuggestions": 2,
      "suggestions": [
        {
          "id": "201",
          "canonicalId": "job:201",
          "domain": "job",
          "label": "Software Engineer",
          "secondaryLabel": "CloudMatrix Inc",
          "navigationPath": "/app/user/job-detail/job-detail.html?id=201"
        }
      ]
    }
  }
  ```

---

### 2.3 Blended Query Suggestions (Module 33)
- **Endpoint**: `GET /api/v1/search/query-suggestions`
- **Method in `search.api.js`**: `searchApi.getQuerySuggestions(query, category, limit, signal)`
- **Query Parameters**:
  - `q`: Query prefix
  - `category`: Optional domain category
  - `limit`: Max suggestions (default: 10)
- **Response Structure**:
  ```json
  {
    "status": 200,
    "data": {
      "query": "jav",
      "totalSuggestions": 2,
      "suggestions": [
        { "query": "java architect", "source": "RECENT", "score": 1.0 },
        { "query": "javascript engineer", "source": "POPULAR", "score": 0.5 }
      ]
    }
  }
  ```

---

### 2.4 Recent Search History Lifecycle (Module 33)
- **Fetch Recent History**: `GET /api/v1/search/recent?limit=10`
- **Save Search Record**: `POST /api/v1/search/recent` with `{ query, category }`
- **Delete Single Item**: `DELETE /api/v1/search/recent/{id}`
- **Clear All History**: `DELETE /api/v1/search/recent`

---

### 2.5 Trending Popular Searches (Module 33)
- **Endpoint**: `GET /api/v1/search/popular?category=...&limit=...`
- Returns privacy-screened trending queries (`uniqueUsersCount >= 2`) with rank and category.

---

## 3. Network Resilience & Cancellation
- Autocomplete typing cancels prior in-flight requests using `AbortController.abort()`.
- HTTP 401 triggers token refresh via `authManager.refreshToken()` before retrying.
- HTTP 5xx or network errors are converted into clean user-facing error notifications with retry actions.

