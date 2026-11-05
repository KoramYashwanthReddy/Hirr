# API and Frontend Performance Optimization

## 1. Backend REST API Optimizations

- **Smaller DTO Payloads**: Endpoint `/api/recruiter/analytics` returns lean `RecruitmentAnalyticsSummaryDto` containing only verified counts and conversion rates without embedding heavyweight candidate entities.
- **Cache-Aside Integration**: The controller resolves summary metrics from Redis in $< 2\text{ ms}$ on cache hits.
- **Strict Bounded Pagination**: Paginated repository endpoints enforce safe maximum page sizes (e.g. 50 items per page) to eliminate unbounded memory consumption.

## 2. Frontend Recruiter Workspace Improvements

- **Debounced Period Filtering**:
  Selecting time windows ("7d", "30d", "90d", "12M") is debounced by 250ms in `analytics.js`. Rapid selector toggles collapse into a single network invocation.
- **Request Sequencing & Token Tracking**:
  Each outgoing request increments `latestRequestId`. Stale responses from slow or out-of-order responses are discarded, ensuring the UI always reflects the user's latest selection.
- **Preservation of 4-File Feature Folder Rule**:
  `src/main/resources/static/app/recruiter/analytics/` retains strictly:
  1. `analytics.html`
  2. `analytics.css`
  3. `analytics.js`
  4. `analytics.api.js`

