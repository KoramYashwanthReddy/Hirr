# Individual job poster UI audit

**Workspace:** `frontend/app/individual-poster/`  
**Current inventory:** 15 HTML/JS/CSS/TypeScript files (4 HTML, 6 JS/TS, 5 CSS).  
**Filename-matched frontend tests:** 1 (from 192 total browser/unit UI test files). These counts do not prove execution or quality.

## Current documented UI flow

**Primary action:** Create and manage an eligible individual job.

```mermaid
flowchart LR
    Person[Individual job poster] --> Route[Workspace route]
    Route --> UI[HTML / JS UI]
    UI --> Client[Feature API client / fetch]
    Client --> API[Backend API]
    API --> State[Persisted server state]
    State --> UI
```

## UI files in workspace (first 60)

- `frontend/app/individual-poster/api.js`
- `frontend/app/individual-poster/dashboard/dashboard.css`
- `frontend/app/individual-poster/dashboard/dashboard.html`
- `frontend/app/individual-poster/dashboard/dashboard.js`
- `frontend/app/individual-poster/index.html`
- `frontend/app/individual-poster/jobs/jobs.css`
- `frontend/app/individual-poster/jobs/jobs.html`
- `frontend/app/individual-poster/jobs/jobs.js`
- `frontend/app/individual-poster/layout/sidebar/sidebar.css`
- `frontend/app/individual-poster/layout/sidebar/sidebar.js`
- `frontend/app/individual-poster/layout/topbar/topbar.css`
- `frontend/app/individual-poster/layout/topbar/topbar.js`
- `frontend/app/individual-poster/verification/verification.css`
- `frontend/app/individual-poster/verification/verification.html`
- `frontend/app/individual-poster/verification/verification.js`

## Related test files

- `frontend/tests/module34-role-based-ui-individual-poster.test.mjs`

## Improved enterprise UI flow

**Target work:** Prove eligibility, identity and payment rules server-side; simplify posting; prevent impersonation/fraud; expose clear job and billing state.

```mermaid
flowchart LR
    Person[Individual job poster] --> Route[Owned route + deep-link contract]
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
