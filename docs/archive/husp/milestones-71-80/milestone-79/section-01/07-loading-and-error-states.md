# HUSP Module 79 — Document 07
## Loading, Empty, and Error State Lifecycle Management

### 1. State Machine Definitions

The search interface operates as a finite-state machine governed by `SEARCH_STATUS`:
- `IDLE`: Initial page load prior to query execution.
- `LOADING`: Asynchronous search execution in flight. Displays animated skeleton card loaders (`.srch-loading-state`), disables redundant submissions, and preserves existing UI scroll position.
- `SUCCESS`: Valid results rendered. Toolbar counts updated, pagination rendered, snippets highlighted.
- `EMPTY`: Valid query executed but yielded 0 results. Activates Module 78 Zero-Result Recovery subsystem, renders empty state tips, and suggests filter relaxation.
- `ERROR`: Network failure, HTTP 400 validation error, 401/403 authorization denial, or downstream OpenSearch timeout. Displays `#srch-error-state` with retry trigger.

---

### 2. Error Categorization and Recovery

| Error Type | Status Code | UI Treatment | Recovery Action |
|---|---|---|---|
| **Validation Failure** | HTTP 400 | Warning alert banner with syntax clarification. | Correct query syntax or remove invalid filter. |
| **Authentication Expired** | HTTP 401 | Informative session expiration modal. | Redirect to `/login` or prompt token refresh. |
| **Forbidden / Tenant Boundary** | HTTP 403 | Explicit authorization alert. | Restricts view to authorized enterprise assets. |
| **Network / Downstream Failure** | HTTP 500 / 503 / Offline | `#srch-error-state` banner with descriptive message. | User clicks `#srch-btn-retry` to re-execute search. |

---

### 3. Assistive Technology Status Announcements

Assistive technologies (screen readers) are informed of all lifecycle state transitions via `announceStatus(message)` into `#srch-live-status` (`role="status"`, `aria-live="polite"`, `aria-atomic="true"`):
- `"Searching..."` on request start.
- `"Search completed. Showing N results for \"...\""` on success.
- `"No matching results found. Recovery recommendations available."` on empty.
- `"Search failed. Please click retry."` on error.

