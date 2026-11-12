# Integration operator UI audit

**Workspace:** `frontend/app/integrations/`  
**Current inventory:** 37 HTML/JS/CSS/TypeScript files (10 HTML, 17 JS/TS, 10 CSS).  
**Filename-matched frontend tests:** 14 (from 192 total browser/unit UI test files). These counts do not prove execution or quality.

## Current documented UI flow

**Primary action:** Connect providers and inspect sync/delivery health.

```mermaid
flowchart LR
    Person[Integration operator] --> Route[Workspace route]
    Route --> UI[HTML / JS UI]
    UI --> Client[Feature API client / fetch]
    Client --> API[Backend API]
    API --> State[Persisted server state]
    State --> UI
```

## UI files in workspace (first 60)

- `frontend/app/integrations/alerts/api.js`
- `frontend/app/integrations/alerts/index.html`
- `frontend/app/integrations/alerts/script.js`
- `frontend/app/integrations/alerts/style.css`
- `frontend/app/integrations/analytics/api.js`
- `frontend/app/integrations/analytics/index.html`
- `frontend/app/integrations/analytics/script.js`
- `frontend/app/integrations/analytics/style.css`
- `frontend/app/integrations/core/api.js`
- `frontend/app/integrations/core/index.html`
- `frontend/app/integrations/core/script.js`
- `frontend/app/integrations/core/style.css`
- `frontend/app/integrations/docs/index.html`
- `frontend/app/integrations/docs/script.js`
- `frontend/app/integrations/docs/style.css`
- `frontend/app/integrations/environments/index.html`
- `frontend/app/integrations/environments/script.js`
- `frontend/app/integrations/environments/style.css`
- `frontend/app/integrations/governance/index.html`
- `frontend/app/integrations/governance/script.js`
- `frontend/app/integrations/governance/style.css`
- `frontend/app/integrations/health/api.js`
- `frontend/app/integrations/health/index.html`
- `frontend/app/integrations/health/script.js`
- `frontend/app/integrations/health/style.css`
- `frontend/app/integrations/index.html`
- `frontend/app/integrations/logs/api.js`
- `frontend/app/integrations/logs/index.html`
- `frontend/app/integrations/logs/script.js`
- `frontend/app/integrations/logs/style.css`
- `frontend/app/integrations/readiness/api.js`
- `frontend/app/integrations/readiness/index.html`
- `frontend/app/integrations/readiness/script.js`
- `frontend/app/integrations/readiness/style.css`
- `frontend/app/integrations/script.js`
- `frontend/app/integrations/ui/integration-components.js`
- `frontend/app/integrations/ui/integration-design-system.css`

## Related test files

- `frontend/tests/company-profile-integration.test.mjs`
- `frontend/tests/integration-adapter.test.mjs`
- `frontend/tests/integration-api-keys.test.mjs`
- `frontend/tests/integration-catalog.test.mjs`
- `frontend/tests/integration-consent.test.mjs`
- `frontend/tests/integration-delivery.test.mjs`
- `frontend/tests/integration-lifecycle.test.mjs`
- `frontend/tests/integration-oauth.test.mjs`
- `frontend/tests/integration-permission.test.mjs`
- `frontend/tests/integration-ui-components.test.mjs`
- `frontend/tests/integration-vault.test.mjs`
- `frontend/tests/integration-wizard.test.mjs`
- `frontend/tests/personal-profile-integration.test.mjs`
- `frontend/tests/recommendation-integration.test.mjs`

## Improved enterprise UI flow

**Target work:** Show least-privilege scopes, consent, credential rotation state, sync checkpoints, failures, retries and safe disconnect.

```mermaid
flowchart LR
    Person[Integration operator] --> Route[Owned route + deep-link contract]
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
