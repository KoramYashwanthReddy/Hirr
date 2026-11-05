# HUSP Module 79 — Document 06
## Results Toolbar, Sorting, and Pagination

### 1. Results Toolbar Architecture

The results toolbar (`.srch-toolbar-card`) coordinates navigation, sorting, page size, and layout presentation directly above the result card feed:
- **Result Metrics**: Formatted match count and range indicators (`Showing 1 - 20 of 142 matches`).
- **Mode Badge**: Visual indicator of the current query processing mode (`Standard`, `Boolean AST`, `Query Builder`, `Natural Language`).
- **Page Size Selector (`#srch-size-select`)**: Recruiter-configurable page size options (`10`, `20`, `50`, `100` items per page). Changing page size resets the page index to 0 while preserving all active queries and filters.
- **Sort Selector (`#srch-sort-select`)**: Allows sorting by canonical backend criteria (`relevance`, `recent`, `experience`, `connections`).
- **View Mode Switcher (`.srch-toolbar-views`)**:
  - **List View**: Detailed candidate/job cards with expanded bio, full skill tags, match explanation snippets, and quick action buttons.
  - **Compact View**: Condensed single-line profile summaries allowing rapid visual scanning of high-volume result sets.

---

### 2. Pagination State Preservation

Pagination is handled via `changePage(page, pushHistory)` in `SearchStateManager`.
Key guarantees:
- **Filter Preservation**: Moving between pages preserves all active filters, search mode, sort order, and domain.
- **Boundary Clamping**: Page index is normalized between 0 and 500 to prevent out-of-bounds requests.
- **Zero PushState Loops**: When navigating back or forward in browser history, `popstate` events restore the page index without creating redundant history entries.
- **Accessible Indicators**: The active page button carries `aria-current="page"`, and disabled Previous/Next buttons carry `aria-disabled="true"`.

