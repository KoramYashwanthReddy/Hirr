# Module 35 — Interaction Contracts and Transition Matrix

## 1. Overview
This document specifies the interaction contracts, user input pathways, and state transition rules implemented for Module 35.

---

## 2. Supported Interaction Matrix

| User Action | Input Source | Trigger Event | Canonical State Mutation | Browser History Action | Network API Triggered |
|---|---|---|---|---|---|
| **Submit Search** | `#srch-query-input`, `#srch-btn-submit` | `Enter` key or click | `submittedQuery = cleanText`, `page = 0` | `history.pushState()` | `GET` or `POST /api/v1/search` |
| **Type in Input** | `#srch-query-input` | `input` event | `typedQuery = text` | *None* | `GET /api/v1/search/autocomplete`, `/query-suggestions` |
| **Clear Input** | `#srch-btn-clear` | click | `submittedQuery = ''`, `typedQuery = ''`, `page = 0` | `history.pushState()` | `GET /api/v1/search` |
| **Switch Category Tab** | `#srch-category-tabs .srch-tab-btn` | click | `activeDomain = cleanDomain`, `page = 0` | `history.pushState()` | `GET /api/v1/search` |
| **Apply Sidebar Filters** | `#srch-btn-apply-left` | click | `filters = newFilters`, `page = 0` | `history.pushState()` | `GET /api/v1/search` |
| **Reset Sidebar Filters** | `#srch-btn-reset-left` | click | `filters = emptyDefaults`, `page = 0` | `history.pushState()` | `GET /api/v1/search` |
| **Change Sort Order** | `#srch-sort-select` | `change` event | `sort = cleanSort`, `page = 0` | `history.pushState()` | `GET /api/v1/search` |
| **Navigate Page Number** | `#srch-pagination .srch-page-btn` | click | `page = targetPage` | `history.pushState()` | `GET /api/v1/search` |
| **Browser Back / Forward** | Browser navigation buttons | `popstate` event | State rehydrated from URL / state snapshot | *None* (prevents history loop) | `GET /api/v1/search` |
| **Select Recent Search Chip** | `#srch-recent-chips .srch-recent-chip` | click | `submittedQuery = chipQuery`, `page = 0` | `history.pushState()` | `GET /api/v1/search` |
| **Delete Single History Item** | `.srch-chip-close`, `.srch-ac-delete-btn` | click | *None* (chip element removed) | *None* | `DELETE /api/v1/search/recent/{id}` |
| **Clear All Recent Searches** | `#srch-btn-clear-recent` | click | *None* (chips container hidden) | *None* | `DELETE /api/v1/search/recent` |

---

## 3. UI Synchronization Rules
Whenever a state mutation completes:
1. `syncControlsFromState()` updates visible DOM elements:
   - Sets `#srch-query-input.value = state.submittedQuery`
   - Sets `#srch-query-val.textContent = state.submittedQuery || 'All items'`
   - Updates active class and `aria-selected` on category tab buttons.
   - Updates filter inputs (`#flt-loc-input`, `#flt-comp-input`, `#flt-exp-select`, `#srch-sort-select`).
   - Toggles work mode pill `.active` and `aria-checked` attributes.
2. `updateCategoryTabsUI()` toggles domain section visibility (`#srch-sec-people`, `#srch-sec-jobs`, `#srch-sec-companies`, `#srch-sec-documents`).
3. If search fails, `#srch-error-state` displays with retry action; clicking retry re-executes `executeSearch()` using the active state parameters.

