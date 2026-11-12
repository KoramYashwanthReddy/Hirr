# Platform admin UI audit

**Workspace:** `frontend/app/admin/`  
**Current inventory:** 187 HTML/JS/CSS/TypeScript files (49 HTML, 92 JS/TS, 46 CSS).  
**Filename-matched frontend tests:** 10 (from 192 total browser/unit UI test files). These counts do not prove execution or quality.

## Current documented UI flow

**Primary action:** Review tenant-scoped platform operations and moderate allowed records.

```mermaid
flowchart LR
    Person[Platform admin] --> Route[Workspace route]
    Route --> UI[HTML / JS UI]
    UI --> Client[Feature API client / fetch]
    Client --> API[Backend API]
    API --> State[Persisted server state]
    State --> UI
```

## UI files in workspace (first 60)

- `frontend/app/admin/api-docs/api.js`
- `frontend/app/admin/api-docs/index.html`
- `frontend/app/admin/api-docs/script.js`
- `frontend/app/admin/api-docs/style.css`
- `frontend/app/admin/api.js`
- `frontend/app/admin/applications/api.js`
- `frontend/app/admin/applications/index.html`
- `frontend/app/admin/applications/script.js`
- `frontend/app/admin/applications/style.css`
- `frontend/app/admin/audit-logs/api.js`
- `frontend/app/admin/audit-logs/index.html`
- `frontend/app/admin/audit-logs/script.js`
- `frontend/app/admin/audit-logs/style.css`
- `frontend/app/admin/automation/api.js`
- `frontend/app/admin/automation/index.html`
- `frontend/app/admin/automation/script.js`
- `frontend/app/admin/automation/style.css`
- `frontend/app/admin/billing/api.js`
- `frontend/app/admin/billing/index.html`
- `frontend/app/admin/billing/script.js`
- `frontend/app/admin/billing/style.css`
- `frontend/app/admin/calendar/index.html`
- `frontend/app/admin/communications/api.js`
- `frontend/app/admin/communications/index.html`
- `frontend/app/admin/communications/script.js`
- `frontend/app/admin/communications/style.css`
- `frontend/app/admin/companies/api.js`
- `frontend/app/admin/companies/index.html`
- `frontend/app/admin/companies/script.js`
- `frontend/app/admin/companies/style.css`
- `frontend/app/admin/dashboard/api.js`
- `frontend/app/admin/dashboard/index.html`
- `frontend/app/admin/dashboard/script.js`
- `frontend/app/admin/dashboard/style.css`
- `frontend/app/admin/duplicate-reconciliation/duplicate-reconciliation.api.js`
- `frontend/app/admin/duplicate-reconciliation/duplicate-reconciliation.css`
- `frontend/app/admin/duplicate-reconciliation/duplicate-reconciliation.html`
- `frontend/app/admin/duplicate-reconciliation/duplicate-reconciliation.js`
- `frontend/app/admin/features/api.js`
- `frontend/app/admin/features/index.html`
- `frontend/app/admin/features/script.js`
- `frontend/app/admin/features/style.css`
- `frontend/app/admin/index.html`
- `frontend/app/admin/integrations/api.js`
- `frontend/app/admin/integrations/index.html`
- `frontend/app/admin/integrations/script.js`
- `frontend/app/admin/integrations/style.css`
- `frontend/app/admin/interviews/api.js`
- `frontend/app/admin/interviews/index.html`
- `frontend/app/admin/interviews/script.js`
- `frontend/app/admin/interviews/style.css`
- `frontend/app/admin/jobs/index.html`
- `frontend/app/admin/jobs/jobs.api.js`
- `frontend/app/admin/jobs/jobs.css`
- `frontend/app/admin/jobs/jobs.js`
- `frontend/app/admin/navigation/api.js`
- `frontend/app/admin/navigation/index.html`
- `frontend/app/admin/navigation/script.js`
- `frontend/app/admin/navigation/sidebar.html`
- `frontend/app/admin/navigation/style.css`
- Plus 127 additional UI files in this workspace.

## Related test files

- `frontend/tests/admin-job-operations.test.mjs`
- `frontend/tests/company-admin-job-workspace.test.mjs`
- `frontend/tests/module40-admin-owner-interviewer-search-ux.test.mjs`
- `frontend/tests/module41-search-governance-admin.test.mjs`
- `frontend/tests/super-admin-job-operations.test.mjs`
- `frontend/tests/superadmin-referral-command-center.test.mjs`
- `frontend/tests/superadmin-referral-financial.test.mjs`
- `frontend/tests/superadmin-referral-fraud-investigation.test.mjs`
- `frontend/tests/superadmin-referral-killswitch.test.mjs`
- `frontend/tests/superadmin-referral-policy.test.mjs`

## Improved enterprise UI flow

**Target work:** Verify staff roles, tenant filters, safe bulk actions, audit trails, reversible moderation and no accidental superadmin privilege.

```mermaid
flowchart LR
    Person[Platform admin] --> Route[Owned route + deep-link contract]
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
