# Hirr Unified Search Platform (HUSP) — Module 49: Search Interaction Integration

## 1. Overview
HUSP search interactions encompass autocomplete, instant prefix typeahead, query suggestions, user recent search history, and popular search aggregations. All interaction features are integrated with tenant and role boundary isolation.

---

## 2. Interaction APIs & Contracts

### 2.1 Autocomplete & Prefix Typeahead
- **Endpoint**: `GET /api/v1/search/autocomplete?q={prefix}&domain={domain}&limit={limit}`
- **Security**:
  - `domain=job` or `domain=company`: Permitted for all callers including anonymous.
  - `domain=candidate` or `domain=document`: Strictly requires `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, or platform `ADMIN`.
- **Latency Requirement**: < 50ms p95 response time.
- **Payload**:
  ```json
  {
    "success": true,
    "message": "Autocomplete suggestions retrieved successfully",
    "data": {
      "prefix": "sof",
      "suggestions": [
        { "text": "Software Engineer", "domain": "job", "score": 12.4 },
        { "text": "Software Architect", "domain": "job", "score": 11.8 }
      ]
    }
  }
  ```

### 2.2 Query Suggestions
- **Endpoint**: `GET /api/v1/search/query-suggestions?q={prefix}&category={category}`
- Combines popular search queries with recent user history to provide predictive suggestions.
- Automatically excludes suppressed or offensive terms.

### 2.3 User Recent Search History
- **Endpoints**:
  - `GET /api/v1/search/recent` — Fetch recent queries for the authenticated user.
  - `POST /api/v1/search/recent` — Manually save or track a query.
  - `DELETE /api/v1/search/recent/{id}` — Delete a single history entry.
  - `DELETE /api/v1/search/recent` — Clear entire personal search history.
- **Privacy & Isolation**:
  - History is strictly scoped to `principal.id`.
  - Anonymous callers cannot access or store history (returns HTTP 401/403).
  - Users cannot view, modify, or delete search history belonging to any other user.

### 2.4 Popular Searches
- **Endpoint**: `GET /api/v1/search/popular?category={cat}&limit={limit}`
- Aggregated across search submissions over rolling 7-day windows.
- Tenant-scoped: When queried by an authenticated recruiter or company admin, popular searches are aggregated across the caller's tenant; anonymous callers receive global aggregate trends.

