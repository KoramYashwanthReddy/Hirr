# Module 35 — Request Lifecycle and Stale Response Protection

## 1. Overview
In search applications, rapid user interactions (such as modifying query terms, switching tabs, applying multiple filters, or paging quickly) produce overlapping, out-of-order network responses. Module 35 enforces request sequencing and cancellation to guarantee that older slow responses never overwrite newer search results.

---

## 2. Request Lifecycle Architecture

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Controller as search.js
    participant State as search-state.js
    participant API as search.api.js
    participant Backend as HUSP Backend

    User->>Controller: Initiates Search A (reqId: 1)
    Controller->>State: beginSearchRequest()
    State->>State: reqId = 1, status = LOADING
    Controller->>API: search(queryA, { signal: signal1 })
    API->>Backend: HTTP GET /api/v1/search?q=queryA

    Note over User,Backend: Before Search A completes, User triggers Search B!
    User->>Controller: Initiates Search B (reqId: 2)
    Controller->>State: beginSearchRequest()
    State->>State: Abort signal1!<br/>reqId = 2, status = LOADING
    Controller->>API: search(queryB, { signal: signal2 })
    API->>Backend: HTTP GET /api/v1/search?q=queryB

    Backend-->>API: Response B arrives first
    API-->>Controller: HTTP 200 (queryB data)
    Controller->>State: handleSearchSuccess(reqId: 2, dataB)
    Note over State: reqId 2 === currentRequestId (2)<br/>State updated to SUCCESS!
    State-->>Controller: true -> Render queryB results

    Backend-->>API: Stale Response A arrives late
    API-->>Controller: HTTP 200 (queryA data)
    Controller->>State: handleSearchSuccess(reqId: 1, dataA)
    Note over State: reqId 1 !== currentRequestId (2)<br/>DROPPED AS STALE!
    State-->>Controller: false -> Ignore without DOM changes!
```

---

## 3. Implementation Details

### 3.1 Request Sequencing via `currentRequestId`
- Every full-search request increments `this.currentRequestId`.
- When an API response or error arrives, `handleSearchSuccess(requestId, data)` or `handleSearchError(requestId, error)` checks:
  ```javascript
  if (!this.isCurrentRequest(requestId)) {
      return false; // Safely dropped
  }
  ```
- This completely prevents stale results from replacing newer ones.

### 3.2 `AbortController` Cancellation
- `beginSearchRequest()` aborts any pending `searchAbortController` before starting a new search.
- When an `AbortError` is caught, `handleSearchError` verifies that the error resulted from an intentional user abort and suppresses error banners:
  ```javascript
  if (error.name === 'AbortError' || (this.searchAbortController && this.searchAbortController.signal.aborted)) {
      return false; // Do not treat as application failure
  }
  ```
- The interface avoids flashing false error messages when users type rapidly or click between tabs.

