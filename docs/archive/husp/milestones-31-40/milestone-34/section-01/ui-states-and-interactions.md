# Module 34 — UI States and Interaction Flows

## 1. Overview
Module 34 manages user interaction states across all stages of search: input typing, instant autocomplete, search execution, result rendering, and domain navigation.

---

## 2. Interaction Flows

### 2.1 Autocomplete & Suggestion Flow
```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Input as Search Input (#srch-query-input)
    participant Controller as Search Controller (search.js)
    participant API as Search API (search.api.js)
    participant Dropdown as Dropdown (#srch-autocomplete-dropdown)

    User->>Input: Focus on input (empty)
    Input->>Controller: triggerAutocomplete("")
    Controller->>API: getRecentSearches(5) + getPopularSearches(5)
    API-->>Controller: Return recent + trending queries
    Controller->>Dropdown: Render Recent Searches & Trending Searches groups
    Dropdown-->>User: Display zero-state dropdown

    User->>Input: Types "java"
    Input->>Controller: Input event (debounced 200ms)
    Note over Controller: Abort previous controller.<br/>Spawn new AbortController.
    Controller->>API: getAutocomplete("java") + getQuerySuggestions("java")
    API-->>Controller: Return entity matches + query suggestions
    Note over Controller: Verify input.value === "java" (race-check)
    Controller->>Dropdown: Render blended suggestions with highlighted terms
    Dropdown-->>User: Display suggestions listbox
```

### 2.2 Keyboard Navigation Sequence
- `ArrowDown`: Moves selection down through `.srch-ac-item` list, scrolling smoothly.
- `ArrowUp`: Moves selection up.
- `Escape`: Closes autocomplete dropdown immediately and clears active selection.
- `Enter`:
  - If a suggestion is active:
    - If entity suggestion: navigates immediately to entity details (`navigationPath`).
    - If query suggestion: populates query into input and executes unified search.
  - If no suggestion is active: executes unified search with current input value.

### 2.3 Search Execution & State Transitions

| State | Trigger | Visual Elements | Accessible Announcement |
|---|---|---|---|
| **Loading** | User submits search or changes page/filter | `#srch-loading-state` displayed with shimmer skeletons; `#srch-btn-submit` disabled; prior results hidden. | `role="status"` "Loading search results" |
| **Success (Results)** | HTTP 200 with matching items | Skeletons hidden; `#srch-results-container` visible; toolbar showing total count; domain sections populated; pagination rendered. | `aria-live="polite"` "Showing X of Y matches" |
| **Empty Results** | HTTP 200 with totalCount = 0 | `#srch-empty-state` displayed with icon, search query, and 4 actionable tips. Results hidden. | "No results found for {query}" |
| **Partial Success** | `partialResults: true` in response | Results rendered; `#srch-partial-banner` displayed at top of feed explaining transient domain delays. | `role="alert"` Warning banner |
| **Error** | Network timeout, HTTP 5xx | Skeletons hidden; `#srch-error-state` displayed with friendly error description and "Retry Search" button. | `role="alert"` Error alert |

---

## 3. Domain Tab Navigation
- Active tab highlights with blue indicator and bold typography.
- Tab badges reflect matching counts per domain (`count-all`, `count-people`, `count-jobs`, `count-companies`, `count-documents`).
- Clicking a domain tab updates `currentParams.type`, resets `currentParams.page = 0`, preserves active filters, synchronizes the URL via `history.pushState`, and triggers search execution.

