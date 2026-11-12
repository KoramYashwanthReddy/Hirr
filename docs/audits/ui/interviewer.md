# Interviewer UI audit

**Workspace:** `frontend/app/interviewer/`  
**Current inventory:** 57 HTML/JS/CSS/TypeScript files (15 HTML, 28 JS/TS, 14 CSS).  
**Filename-matched frontend tests:** 3 (from 192 total browser/unit UI test files). These counts do not prove execution or quality.

## Current documented UI flow

**Primary action:** Open assigned interview context and submit scorecard.

```mermaid
flowchart LR
    Person[Interviewer] --> Route[Workspace route]
    Route --> UI[HTML / JS UI]
    UI --> Client[Feature API client / fetch]
    Client --> API[Backend API]
    API --> State[Persisted server state]
    State --> UI
```

## UI files in workspace (first 60)

- `frontend/app/interviewer/api.js`
- `frontend/app/interviewer/calendar/calendar.api.js`
- `frontend/app/interviewer/calendar/calendar.css`
- `frontend/app/interviewer/calendar/calendar.html`
- `frontend/app/interviewer/calendar/calendar.js`
- `frontend/app/interviewer/candidate-profile/candidate-profile.api.js`
- `frontend/app/interviewer/candidate-profile/candidate-profile.css`
- `frontend/app/interviewer/candidate-profile/candidate-profile.html`
- `frontend/app/interviewer/candidate-profile/candidate-profile.js`
- `frontend/app/interviewer/candidates/candidates.api.js`
- `frontend/app/interviewer/candidates/candidates.css`
- `frontend/app/interviewer/candidates/candidates.html`
- `frontend/app/interviewer/candidates/candidates.js`
- `frontend/app/interviewer/dashboard/dashboard.api.js`
- `frontend/app/interviewer/dashboard/dashboard.css`
- `frontend/app/interviewer/dashboard/dashboard.html`
- `frontend/app/interviewer/dashboard/dashboard.js`
- `frontend/app/interviewer/dashboard/index.html`
- `frontend/app/interviewer/evaluation-form/evaluation-form.api.js`
- `frontend/app/interviewer/evaluation-form/evaluation-form.css`
- `frontend/app/interviewer/evaluation-form/evaluation-form.html`
- `frontend/app/interviewer/evaluation-form/evaluation-form.js`
- `frontend/app/interviewer/evaluations/evaluations.api.js`
- `frontend/app/interviewer/evaluations/evaluations.css`
- `frontend/app/interviewer/evaluations/evaluations.html`
- `frontend/app/interviewer/evaluations/evaluations.js`
- `frontend/app/interviewer/index.html`
- `frontend/app/interviewer/interview-details/interview-details.api.js`
- `frontend/app/interviewer/interview-details/interview-details.css`
- `frontend/app/interviewer/interview-details/interview-details.html`
- `frontend/app/interviewer/interview-details/interview-details.js`
- `frontend/app/interviewer/interviews/interviews.api.js`
- `frontend/app/interviewer/interviews/interviews.css`
- `frontend/app/interviewer/interviews/interviews.html`
- `frontend/app/interviewer/interviews/interviews.js`
- `frontend/app/interviewer/layout/sidebar/sidebar.api.js`
- `frontend/app/interviewer/layout/sidebar/sidebar.css`
- `frontend/app/interviewer/layout/sidebar/sidebar.html`
- `frontend/app/interviewer/layout/sidebar/sidebar.js`
- `frontend/app/interviewer/layout/topbar/topbar.api.js`
- `frontend/app/interviewer/layout/topbar/topbar.css`
- `frontend/app/interviewer/layout/topbar/topbar.html`
- `frontend/app/interviewer/layout/topbar/topbar.js`
- `frontend/app/interviewer/notifications/notifications.api.js`
- `frontend/app/interviewer/notifications/notifications.css`
- `frontend/app/interviewer/notifications/notifications.html`
- `frontend/app/interviewer/notifications/notifications.js`
- `frontend/app/interviewer/profile/profile.api.js`
- `frontend/app/interviewer/profile/profile.css`
- `frontend/app/interviewer/profile/profile.html`
- `frontend/app/interviewer/profile/profile.js`
- `frontend/app/interviewer/script.js`
- `frontend/app/interviewer/settings/settings.api.js`
- `frontend/app/interviewer/settings/settings.css`
- `frontend/app/interviewer/settings/settings.html`
- `frontend/app/interviewer/settings/settings.js`
- `frontend/app/interviewer/style.css`

## Related test files

- `frontend/tests/interviewer-dashboard.test.mjs`
- `frontend/tests/interviewer-workspace.test.mjs`
- `frontend/tests/module40-admin-owner-interviewer-search-ux.test.mjs`

## Improved enterprise UI flow

**Target work:** Minimize candidate data, keep feedback private, support accommodations/timezone, and clearly show draft/submitted state.

```mermaid
flowchart LR
    Person[Interviewer] --> Route[Owned route + deep-link contract]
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
