# Hiring manager UI audit

**Workspace:** `frontend/app/hiring-manager/`  
**Current inventory:** 23 HTML/JS/CSS/TypeScript files (12 HTML, 8 JS/TS, 3 CSS).  
**Filename-matched frontend tests:** 2 (from 192 total browser/unit UI test files). These counts do not prove execution or quality.

## Current documented UI flow

**Primary action:** Review requisitions and assigned applicants.

```mermaid
flowchart LR
    Person[Hiring manager] --> Route[Workspace route]
    Route --> UI[HTML / JS UI]
    UI --> Client[Feature API client / fetch]
    Client --> API[Backend API]
    API --> State[Persisted server state]
    State --> UI
```

## UI files in workspace (first 60)

- `frontend/app/hiring-manager/api.js`
- `frontend/app/hiring-manager/calendar/index.html`
- `frontend/app/hiring-manager/candidates/candidates.js`
- `frontend/app/hiring-manager/candidates/index.html`
- `frontend/app/hiring-manager/dashboard/index.html`
- `frontend/app/hiring-manager/decisions/decisions.api.js`
- `frontend/app/hiring-manager/decisions/decisions.js`
- `frontend/app/hiring-manager/decisions/index.html`
- `frontend/app/hiring-manager/index.html`
- `frontend/app/hiring-manager/interviews/index.html`
- `frontend/app/hiring-manager/jobs/index.html`
- `frontend/app/hiring-manager/jobs/jobs.css`
- `frontend/app/hiring-manager/jobs/jobs.js`
- `frontend/app/hiring-manager/notifications/index.html`
- `frontend/app/hiring-manager/profile/profile.api.js`
- `frontend/app/hiring-manager/profile/profile.css`
- `frontend/app/hiring-manager/profile/profile.html`
- `frontend/app/hiring-manager/profile/profile.js`
- `frontend/app/hiring-manager/reports/index.html`
- `frontend/app/hiring-manager/script.js`
- `frontend/app/hiring-manager/settings/index.html`
- `frontend/app/hiring-manager/style.css`
- `frontend/app/hiring-manager/support/index.html`

## Related test files

- `frontend/tests/hiring-manager-dashboard.test.mjs`
- `frontend/tests/hiring-manager-requisition-workspace.test.mjs`

## Improved enterprise UI flow

**Target work:** Prioritize actionable scoped work, clear approvals, structured feedback, accessibility and candidate privacy.

```mermaid
flowchart LR
    Person[Hiring manager] --> Route[Owned route + deep-link contract]
    Route --> Access[Authenticated role and tenant context]
    Access --> Accessible[Keyboard, screen-reader, mobile states]
    Accessible --> Client[Shared transport, correlation, cancellation]
    Client --> API[Versioned API + server authorization]
    API --> Durable[Persisted workflow state]
    Durable --> UX[Confirmed success / empty / failure recovery]
    UX --> Telemetry[Privacy-safe product and reliability metrics]
    Telemetry --> Person
```

## UI acceptance work

- Trace each primary action from page entry through API request to persisted server response; show accurate loading, validation, empty, success, unauthorized, conflict, timeout, and retry states.
- Verify keyboard-only navigation, visible focus, labels, semantic landmarks, contrast, zoom/reflow, screen-reader announcements, reduced motion, mobile layouts and localization for critical journeys.
- Audit untrusted API/URL/imported content at DOM sinks; preserve backend authorization and never put long-lived/provider secrets in browser storage.
- Check direct links, refresh, logout, session expiry, role change, proxy routes, cache headers, and error pages in the selected production UI profile.
- Add real-browser tests for the persona's complete critical workflows and failure paths; record browser/tool versions and artifacts.
