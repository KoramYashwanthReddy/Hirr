# Module 33 — Blended Query Suggestions Design

## 1. Overview
The Query Suggestions endpoint (`GET /api/v1/search/query-suggestions?q=...`) provides dynamic search suggestions as users begin typing. It blends personalized recent search history (`source = "RECENT"`) with aggregated trending popular searches (`source = "POPULAR"`), while maintaining strict differentiation from Module 32's entity autocomplete (`GET /api/v1/search/autocomplete`).

## 2. Key Differences: Query Suggestions vs. Autocomplete
| Attribute | Module 32: Autocomplete Engine | Module 33: Query Suggestions |
|---|---|---|
| **Endpoint** | `GET /api/v1/search/autocomplete?q=...` | `GET /api/v1/search/query-suggestions?q=...` |
| **Output Type** | Direct entity records (Candidates, Jobs, Companies) | Suggested query phrases (Strings) |
| **Data Source** | OpenSearch index edge-n-grams & completion analyzers | Relational history tables & aggregated search logs |
| **Personalization** | Global/Tenant catalog matches | User-specific recent searches + trending popular queries |
| **Action upon Click** | Navigate directly to entity details (e.g. Job #123) | Populate search input bar and execute unified search |

## 3. Suggestion Blending Strategy
1. **Query Matching & Normalization**:
   - The query prefix `q` is trimmed and validated (must meet minimum prefix length, default: 1 char).
2. **Personal Recent Queries (`source = "RECENT"`)**:
   - If the user is authenticated, recent searches matching `LOWER(query) LIKE prefix%` are retrieved, ordered by recency (`created_at DESC`).
   - Given higher priority/score (`1.0`) because personal historical intent reflects higher immediate relevance.
3. **Aggregated Popular Queries (`source = "POPULAR"`)**:
   - Popular queries matching `LOWER(query) LIKE prefix%` and satisfying the privacy threshold (`unique_users_count >= minUniqueUsers`) are retrieved, ordered by popularity (`search_count DESC`).
   - Given secondary priority/score (`0.5`).
4. **Deduplication & Union**:
   - A normalized case-insensitive set tracks queries already emitted.
   - If a query appears in both personal history and popular searches, the `RECENT` variant is preserved, preventing duplicate suggestions.
5. **Top-K Truncation**:
   - The blended list is bounded by `limit` (default: 10, max: 20).

## 4. Response Envelope
```json
{
  "query": "jav",
  "totalSuggestions": 2,
  "suggestions": [
    {
      "query": "java architect",
      "source": "RECENT",
      "category": "JOB",
      "score": 1.0
    },
    {
      "query": "javascript developer",
      "source": "POPULAR",
      "category": null,
      "score": 0.5
    }
  ],
  "executionTimeMs": 4
}
```

## 5. Security & Fallback
- Anonymous/unauthenticated users can freely call `GET /api/v1/search/query-suggestions?q=...`. In this mode, no recent searches are queried (`userId == null`), and the suggestions are populated entirely by privacy-screened popular queries.
- Errors or database timeouts degrade gracefully to an empty suggestion list rather than returning HTTP 500.

