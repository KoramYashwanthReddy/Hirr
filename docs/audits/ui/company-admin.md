# Company administrator UI audit

**Workspace:** `frontend/app/company-admin/`  
**Current inventory:** 60 HTML/JS/CSS/TypeScript files (16 HTML, 29 JS/TS, 15 CSS).  
**Filename-matched frontend tests:** 1 (from 192 total browser/unit UI test files). These counts do not prove execution or quality.

## Current documented UI flow

**Primary action:** Manage company team, roles, departments and job operations.

```mermaid
flowchart LR
    Person[Company administrator] --> Route[Workspace route]
    Route --> UI[HTML / JS UI]
    UI --> Client[Feature API client / fetch]
    Client --> API[Backend API]
    API --> State[Persisted server state]
    State --> UI
```

## UI files in workspace (first 60)

- `frontend/app/company-admin/applications/applications.api.js`
- `frontend/app/company-admin/applications/applications.css`
- `frontend/app/company-admin/applications/applications.js`
- `frontend/app/company-admin/applications/index.html`
- `frontend/app/company-admin/audit/audit.api.js`
- `frontend/app/company-admin/audit/audit.css`
- `frontend/app/company-admin/audit/audit.js`
- `frontend/app/company-admin/audit/index.html`
- `frontend/app/company-admin/calendar/index.html`
- `frontend/app/company-admin/dashboard/dashboard.api.js`
- `frontend/app/company-admin/dashboard/dashboard.css`
- `frontend/app/company-admin/dashboard/dashboard.js`
- `frontend/app/company-admin/dashboard/index.html`
- `frontend/app/company-admin/index.html`
- `frontend/app/company-admin/intelligence/index.html`
- `frontend/app/company-admin/intelligence/intelligence.api.js`
- `frontend/app/company-admin/intelligence/intelligence.css`
- `frontend/app/company-admin/intelligence/intelligence.js`
- `frontend/app/company-admin/interviews/index.html`
- `frontend/app/company-admin/interviews/interviews.api.js`
- `frontend/app/company-admin/interviews/interviews.css`
- `frontend/app/company-admin/interviews/interviews.js`
- `frontend/app/company-admin/jobs/index.html`
- `frontend/app/company-admin/jobs/jobs.api.js`
- `frontend/app/company-admin/jobs/jobs.css`
- `frontend/app/company-admin/jobs/jobs.js`
- `frontend/app/company-admin/layout/auth-guard.js`
- `frontend/app/company-admin/layout/layout.css`
- `frontend/app/company-admin/layout/profile-menu/profile-menu.api.js`
- `frontend/app/company-admin/layout/profile-menu/profile-menu.css`
- `frontend/app/company-admin/layout/profile-menu/profile-menu.html`
- `frontend/app/company-admin/layout/profile-menu/profile-menu.js`
- `frontend/app/company-admin/layout/sidebar/sidebar.api.js`
- `frontend/app/company-admin/layout/sidebar/sidebar.css`
- `frontend/app/company-admin/layout/sidebar/sidebar.html`
- `frontend/app/company-admin/layout/sidebar/sidebar.js`
- `frontend/app/company-admin/layout/topbar/topbar.api.js`
- `frontend/app/company-admin/layout/topbar/topbar.css`
- `frontend/app/company-admin/layout/topbar/topbar.html`
- `frontend/app/company-admin/layout/topbar/topbar.js`
- `frontend/app/company-admin/pipeline/index.html`
- `frontend/app/company-admin/pipeline/pipeline.api.js`
- `frontend/app/company-admin/pipeline/pipeline.css`
- `frontend/app/company-admin/pipeline/pipeline.js`
- `frontend/app/company-admin/profile/index.html`
- `frontend/app/company-admin/profile/profile.api.js`
- `frontend/app/company-admin/profile/profile.css`
- `frontend/app/company-admin/profile/profile.js`
- `frontend/app/company-admin/reports/index.html`
- `frontend/app/company-admin/reports/reports.api.js`
- `frontend/app/company-admin/reports/reports.css`
- `frontend/app/company-admin/reports/reports.js`
- `frontend/app/company-admin/settings/index.html`
- `frontend/app/company-admin/settings/settings.api.js`
- `frontend/app/company-admin/settings/settings.css`
- `frontend/app/company-admin/settings/settings.js`
- `frontend/app/company-admin/team/index.html`
- `frontend/app/company-admin/team/team.api.js`
- `frontend/app/company-admin/team/team.css`
- `frontend/app/company-admin/team/team.js`

## Related test files

- `frontend/tests/company-admin-job-workspace.test.mjs`

## Improved enterprise UI flow

**Target work:** Make membership lifecycle, least privilege, invitation/offboarding and company-scoped reporting complete and auditable.

```mermaid
flowchart LR
    Person[Company administrator] --> Route[Owned route + deep-link contract]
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
