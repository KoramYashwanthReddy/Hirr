# Platform superadmin UI audit

**Workspace:** `frontend/app/superadmin/`  
**Current inventory:** 225 HTML/JS/CSS/TypeScript files (57 HTML, 114 JS/TS, 54 CSS).  
**Filename-matched frontend tests:** 5 (from 192 total browser/unit UI test files). These counts do not prove execution or quality.

## Current documented UI flow

**Primary action:** Investigate and execute high-impact platform controls.

```mermaid
flowchart LR
    Person[Platform superadmin] --> Route[Workspace route]
    Route --> UI[HTML / JS UI]
    UI --> Client[Feature API client / fetch]
    Client --> API[Backend API]
    API --> State[Persisted server state]
    State --> UI
```

## UI files in workspace (first 60)

- `frontend/app/superadmin/administrators/api.js`
- `frontend/app/superadmin/administrators/index.html`
- `frontend/app/superadmin/administrators/script.js`
- `frontend/app/superadmin/administrators/style.css`
- `frontend/app/superadmin/analytics/api.js`
- `frontend/app/superadmin/analytics/index.html`
- `frontend/app/superadmin/analytics/script.js`
- `frontend/app/superadmin/analytics/style.css`
- `frontend/app/superadmin/api-docs/api.js`
- `frontend/app/superadmin/api-docs/index.html`
- `frontend/app/superadmin/api-docs/script.js`
- `frontend/app/superadmin/api-docs/style.css`
- `frontend/app/superadmin/api.js`
- `frontend/app/superadmin/applications/api.js`
- `frontend/app/superadmin/applications/index.html`
- `frontend/app/superadmin/applications/script.js`
- `frontend/app/superadmin/applications/style.css`
- `frontend/app/superadmin/audit-logs/api.js`
- `frontend/app/superadmin/audit-logs/index.html`
- `frontend/app/superadmin/audit-logs/script.js`
- `frontend/app/superadmin/audit-logs/style.css`
- `frontend/app/superadmin/automation/api.js`
- `frontend/app/superadmin/automation/index.html`
- `frontend/app/superadmin/automation/script.js`
- `frontend/app/superadmin/automation/style.css`
- `frontend/app/superadmin/billing/analytics/analytics.api.js`
- `frontend/app/superadmin/billing/analytics/analytics.css`
- `frontend/app/superadmin/billing/analytics/analytics.js`
- `frontend/app/superadmin/billing/analytics/index.html`
- `frontend/app/superadmin/billing/api.js`
- `frontend/app/superadmin/billing/index.html`
- `frontend/app/superadmin/billing/operations/index.html`
- `frontend/app/superadmin/billing/operations/operations.api.js`
- `frontend/app/superadmin/billing/operations/operations.css`
- `frontend/app/superadmin/billing/operations/operations.js`
- `frontend/app/superadmin/billing/publishing/index.html`
- `frontend/app/superadmin/billing/publishing/publishing.api.js`
- `frontend/app/superadmin/billing/publishing/publishing.css`
- `frontend/app/superadmin/billing/publishing/publishing.js`
- `frontend/app/superadmin/billing/reconciliation/index.html`
- `frontend/app/superadmin/billing/reconciliation/reconciliation.api.js`
- `frontend/app/superadmin/billing/reconciliation/reconciliation.css`
- `frontend/app/superadmin/billing/reconciliation/reconciliation.js`
- `frontend/app/superadmin/billing/retention/index.html`
- `frontend/app/superadmin/billing/retention/retention.api.js`
- `frontend/app/superadmin/billing/retention/retention.css`
- `frontend/app/superadmin/billing/retention/retention.js`
- `frontend/app/superadmin/billing/script.js`
- `frontend/app/superadmin/billing/style.css`
- `frontend/app/superadmin/cache/cache.js`
- `frontend/app/superadmin/cache/index.html`
- `frontend/app/superadmin/calendar/index.html`
- `frontend/app/superadmin/catalog/catalog.api.js`
- `frontend/app/superadmin/catalog/catalog.css`
- `frontend/app/superadmin/catalog/catalog.js`
- `frontend/app/superadmin/catalog/index.html`
- `frontend/app/superadmin/communications/api.js`
- `frontend/app/superadmin/communications/index.html`
- `frontend/app/superadmin/communications/script.js`
- `frontend/app/superadmin/communications/style.css`
- Plus 165 additional UI files in this workspace.

## Related test files

- `frontend/tests/superadmin-referral-command-center.test.mjs`
- `frontend/tests/superadmin-referral-financial.test.mjs`
- `frontend/tests/superadmin-referral-fraud-investigation.test.mjs`
- `frontend/tests/superadmin-referral-killswitch.test.mjs`
- `frontend/tests/superadmin-referral-policy.test.mjs`

## Improved enterprise UI flow

**Target work:** Require step-up and purpose; separate duties; preview actions; audit/export access; make operations reversible with runbooks.

```mermaid
flowchart LR
    Person[Platform superadmin] --> Route[Owned route + deep-link contract]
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
