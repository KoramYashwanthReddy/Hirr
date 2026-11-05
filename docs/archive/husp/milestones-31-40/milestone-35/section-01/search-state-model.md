# Module 35 — Canonical Search State Model

## 1. Overview
Module 35 establishes a single authoritative in-memory representation of search state (`SearchStateManager` in `frontend/app/user/search/search-state.js`). This eliminates duplicate, conflicting state sources across DOM elements, URL parameters, and ad-hoc JavaScript variables.

---

## 2. Canonical State Schema

```javascript
{
    // Search Intent
    submittedQuery: string,    // Committed search query executed on the backend
    typedQuery: string,        // Ephemeral input text being typed during autocomplete
    activeDomain: string,      // Active domain ('ALL', 'CANDIDATE', 'JOB', 'COMPANY', 'DOCUMENT')

    // Filter & Facet Constraints
    filters: {
        location: string,      // Location text filter
        workMode: string,      // Work mode ('onsite', 'hybrid', 'remote', or '')
        company: string,       // Company text filter
        experience: string,    // Experience level ('entry', 'mid', 'senior', 'lead', or '')
        facets: Object         // Dynamic category facet selections
    },

    // View & Pagination
    sort: string,              // Canonical sort order ('relevance', 'recent', 'title')
    page: number,              // 0-indexed page index (default: 0, bounded [0, 500])
    size: number,              // Result page size (default: 20)

    // Request & Lifecycle Tracking
    status: string,            // Status ('IDLE', 'LOADING', 'SUCCESS', 'EMPTY', 'ERROR')
    requestId: number,         // Generation sequence number for race condition prevention
    totalCount: number,        // Matching records across active categories
    partialResults: boolean,   // True if any domain experienced transient failure
    errorMessage: string|null  // Sanitized user-facing error message
}
```

---

## 3. State Invariants
1. **Submitted vs. Typed Query Separation**:
   - `submittedQuery` represents the committed query driving the results feed, toolbar, and backend API.
   - `typedQuery` tracks the live text inside `#srch-query-input` during autocomplete interactions.
   - Keystroke events update `typedQuery` only; they never alter `submittedQuery` or pollute browser history.
2. **Deterministic Domain Normalization**:
   - Aliases (`people` / `candidates`, `jobs`, `companies`, `documents` / `posts` / `content`) normalize strictly to canonical identifiers: `CANDIDATE`, `JOB`, `COMPANY`, `DOCUMENT`, or `ALL`.
3. **Sort Key Validation**:
   - Only approved canonical sort keys (`relevance`, `recent`, `title`) are accepted; invalid values fall back to `relevance`.
4. **Pagination Boundedness**:
   - `page` is an integer clamped to $\ge 0$ and $\le 500$. Non-numeric or negative values clamp to 0.

---

## 4. State Transitions

| Action | Affected Fields | Side Effects |
|---|---|---|
| `submitQuery(query)` | `submittedQuery = query`, `typedQuery = query`, `page = 0` | Preserves domain, filters, sort; pushes URL history; triggers search. |
| `setTypedQuery(text)` | `typedQuery = text` | Updates live input; does NOT push URL; does NOT reset page. |
| `switchDomain(domain)` | `activeDomain = domain`, `page = 0` | Resets incompatible domain filters; pushes URL history; triggers search. |
| `applyFilters(filters)` | `filters = newFilters`, `page = 0` | Preserves query, domain, sort; pushes URL history; triggers search. |
| `resetFilters()` | `filters = defaults`, `page = 0` | Preserves query, domain, sort; pushes URL history; triggers search. |
| `changeSort(sort)` | `sort = newSort`, `page = 0` | Preserves query, domain, filters; pushes URL history; triggers search. |
| `changePage(page)` | `page = newPage` | Preserves query, domain, filters, sort; pushes URL history; triggers search. |

