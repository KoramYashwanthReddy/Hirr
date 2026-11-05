# Search History Lifecycle & State Transitions

## 1. Overview

Search Execution History captures actual user-triggered search actions. Autocomplete keystrokes, suggestions, and visual navigations are never recorded to prevent clutter and log inflation.

---

## 2. Execution Recording Workflow

1. **Trigger**: User enters a query or applies filters on the Search page and hits "Search" or "Apply Filters".
2. **Execution**: `executeSearch()` invokes `/api/v1/search` with active query and filter criteria.
3. **Capture**: Upon response completion, `searchApi.recordSearchHistory` asynchronously posts the structured snapshot:
   - `query`: The submitted query string.
   - `domain`: Target search domain (`ALL`, `JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`).
   - `status`: Execution outcome (`SUCCESS`, `PARTIAL`, `EMPTY`).
   - `resultsCount`: Number of matching items returned.
   - `durationMs`: Wall-clock latency in milliseconds.
   - `executionSource`: `DIRECT_SEARCH`, `TEMPLATE_EXECUTION`, or `RE_EXECUTION`.
   - `criteria`: Structured JSON representation of all active filter parameters.
4. **Persistence**: `SearchHistoryService.recordExecution` associates the caller's `userId` and `companyId`, ensuring strict tenant isolation.

---

## 3. History Retrieval & Inspection

- **Search-within-History**: Users can filter their history by keywords matching either query text or criteria JSON.
- **Dimensional Filtering**: By Domain, Execution Status (`SUCCESS`, `PARTIAL`, `EMPTY`), and Date Range (7 days, 30 days, 90 days, All time).
- **Sorting**: Ordered by `executed_at DESC` with stable pagination.

---

## 4. Deletion & Privacy

- **Single Item Deletion**: Users can remove specific searches via `DELETE /api/v1/search/history/{id}`. Ownership is verified; unauthorized requests are rejected with 403 Forbidden.
- **Full Clear**: Users can wipe their entire search trail via `DELETE /api/v1/search/history`, executing a single transactional deletion for `user_id`.
- **Scheduled Retention**: A background sweeper prunes records older than 90 days via `SearchHistoryService.pruneOldHistory(90)`.

