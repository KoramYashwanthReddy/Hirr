# Module 38 — Search State, History, and Interaction Management Integration

## 1. Scope
This document specifies how Module 38 integrates with the search state manager (`search-state.js`) created in Module 35, ensuring deep linking, predictable history navigation, request synchronization, and stale response rejection.

---

## 2. Canonical URL Schema
All user interactions on the candidate search interface map to canonical URL search parameters:

| URL Parameter | Type | Default | Description |
|---|---|---|---|
| `q` | string | `""` | Search query string |
| `type` | enum | `ALL` | Active domain (`ALL`, `JOB`, `COMPANY`, `CANDIDATE`, `DOCUMENT`) |
| `page` | integer | `0` | Zero-based page offset |
| `size` | integer | `20` | Results per page |
| `sort` | string | `relevance` | Sort order (`relevance`, `recent`, `title`) |
| `location` | string | `""` | Location text filter |
| `workMode` | string | `""` | Work mode filter (`onsite`, `hybrid`, `remote`) |
| `company` | string | `""` | Company name filter |
| `experience` | string | `""` | Experience level filter (`entry`, `mid`, `senior`, `lead`) |

Example URL:
`/app/user/search/search.html?q=Java+Engineer&type=JOB&location=Bengaluru&workMode=remote&sort=recent&page=0`

---

## 3. Interaction Lifecycles

### 3.1 Browser Navigation (PopState)
When the user clicks the browser Back or Forward button:
1. `window.addEventListener('popstate')` is invoked.
2. `searchState.handlePopState(event)` reconstitutes canonical state from `window.location.search`.
3. `syncControlsFromState()` updates input values, active tabs, and filter pills.
4. `executeSearch()` runs with the restored state without pushing a duplicate history entry (`replaceState` / `pushState = false`).

### 3.2 Request Sequencing & Stale Response Dropping
Rapid user interactions (such as quickly changing filters or submitting multiple queries) could cause out-of-order network responses.
- `searchState.beginSearchRequest()` increments `_currentRequestId` and returns a correlation ID and an `AbortSignal`.
- Prior in-flight search requests are cancelled.
- If a slow response arrives after a newer search was initiated, `searchState.handleSearchSuccess(requestId, data)` returns `false` and the stale payload is silently dropped.

### 3.3 Filter Reset & Recovery
Clicking "Clear Active Filters" in `#srch-empty-state` invokes `searchState.resetFilters(true)`:
1. Filters are cleared in state (`location`, `workMode`, `company`, `experience`).
2. Page index is reset to `0`.
3. URL parameters are sanitized and updated via `history.pushState()`.
4. `executeSearch()` executes immediately, restoring relevant job results.

