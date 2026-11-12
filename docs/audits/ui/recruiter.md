# Recruiter UI audit

**Workspace:** `frontend/app/recruiter/`  
**Current inventory:** 140 HTML/JS/CSS/TypeScript files (35 HTML, 73 JS/TS, 32 CSS).  
**Filename-matched frontend tests:** 6 (from 192 total browser/unit UI test files). These counts do not prove execution or quality.

## Current documented UI flow

**Primary action:** Source, shortlist and move candidates through requisitions.

```mermaid
flowchart LR
    Person[Recruiter] --> Route[Workspace route]
    Route --> UI[HTML / JS UI]
    UI --> Client[Feature API client / fetch]
    Client --> API[Backend API]
    API --> State[Persisted server state]
    State --> UI
```

## UI files in workspace (first 60)

- `frontend/app/recruiter/analytics/analytics.api.js`
- `frontend/app/recruiter/analytics/analytics.css`
- `frontend/app/recruiter/analytics/analytics.html`
- `frontend/app/recruiter/analytics/analytics.js`
- `frontend/app/recruiter/api.js`
- `frontend/app/recruiter/application-details/application-details.api.js`
- `frontend/app/recruiter/application-details/application-details.css`
- `frontend/app/recruiter/application-details/application-details.html`
- `frontend/app/recruiter/application-details/application-details.js`
- `frontend/app/recruiter/applications/applications.api.js`
- `frontend/app/recruiter/applications/applications.css`
- `frontend/app/recruiter/applications/applications.html`
- `frontend/app/recruiter/applications/applications.js`
- `frontend/app/recruiter/calendar/calendar.api.js`
- `frontend/app/recruiter/calendar/calendar.css`
- `frontend/app/recruiter/calendar/calendar.html`
- `frontend/app/recruiter/calendar/calendar.js`
- `frontend/app/recruiter/calendar-sync.api.js`
- `frontend/app/recruiter/calibration/calibration.api.js`
- `frontend/app/recruiter/calibration/calibration.css`
- `frontend/app/recruiter/calibration/calibration.html`
- `frontend/app/recruiter/calibration/calibration.js`
- `frontend/app/recruiter/calibration/index.html`
- `frontend/app/recruiter/candidate-profile/candidate-profile.api.js`
- `frontend/app/recruiter/candidate-profile/candidate-profile.css`
- `frontend/app/recruiter/candidate-profile/candidate-profile.html`
- `frontend/app/recruiter/candidate-profile/candidate-profile.js`
- `frontend/app/recruiter/candidates/candidates.api.js`
- `frontend/app/recruiter/candidates/candidates.css`
- `frontend/app/recruiter/candidates/candidates.html`
- `frontend/app/recruiter/candidates/candidates.js`
- `frontend/app/recruiter/communications/communications.api.js`
- `frontend/app/recruiter/communications/communications.css`
- `frontend/app/recruiter/communications/communications.html`
- `frontend/app/recruiter/communications/communications.js`
- `frontend/app/recruiter/dashboard/dashboard.api.js`
- `frontend/app/recruiter/dashboard/dashboard.css`
- `frontend/app/recruiter/dashboard/dashboard.html`
- `frontend/app/recruiter/dashboard/dashboard.js`
- `frontend/app/recruiter/dashboard/index.html`
- `frontend/app/recruiter/decisions/decisions.api.js`
- `frontend/app/recruiter/decisions/decisions.css`
- `frontend/app/recruiter/decisions/decisions.html`
- `frontend/app/recruiter/decisions/decisions.js`
- `frontend/app/recruiter/feedback/feedback.api.js`
- `frontend/app/recruiter/feedback/feedback.css`
- `frontend/app/recruiter/feedback/feedback.html`
- `frontend/app/recruiter/feedback/feedback.js`
- `frontend/app/recruiter/hiring-decisions.api.js`
- `frontend/app/recruiter/index.html`
- `frontend/app/recruiter/interview-details/interview-details.api.js`
- `frontend/app/recruiter/interview-details/interview-details.css`
- `frontend/app/recruiter/interview-details/interview-details.html`
- `frontend/app/recruiter/interview-details/interview-details.js`
- `frontend/app/recruiter/interview-evaluation.api.js`
- `frontend/app/recruiter/interview-planning.api.js`
- `frontend/app/recruiter/interview-scheduling/interview-scheduling.api.js`
- `frontend/app/recruiter/interview-scheduling/interview-scheduling.css`
- `frontend/app/recruiter/interview-scheduling/interview-scheduling.html`
- `frontend/app/recruiter/interview-scheduling/interview-scheduling.js`
- Plus 80 additional UI files in this workspace.

## Related test files

- `frontend/tests/module39-recruiter-search-ux.test.mjs`
- `frontend/tests/recruiter-candidate-discovery.test.mjs`
- `frontend/tests/recruiter-candidate-search.test.mjs`
- `frontend/tests/recruiter-job-workspace.test.mjs`
- `frontend/tests/recruiter-referral-pipeline.test.mjs`
- `frontend/tests/recruiter-referral-workspace.test.mjs`

## Improved enterprise UI flow

**Target work:** Unify sourcing/search, projects, notes/tasks, candidate consent, pipeline, outreach metrics and fast keyboard-accessible queue.

```mermaid
flowchart LR
    Person[Recruiter] --> Route[Owned route + deep-link contract]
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
