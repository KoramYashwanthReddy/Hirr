# New candidate or employer UI audit

**Workspace:** `frontend/app/onboarding/`  
**Current inventory:** 10 HTML/JS/CSS/TypeScript files (3 HTML, 4 JS/TS, 3 CSS).  
**Filename-matched frontend tests:** 0 (from 192 total browser/unit UI test files). These counts do not prove execution or quality.

## Current documented UI flow

**Primary action:** Complete account and role-specific setup.

```mermaid
flowchart LR
    Person[New candidate or employer] --> Route[Workspace route]
    Route --> UI[HTML / JS UI]
    UI --> Client[Feature API client / fetch]
    Client --> API[Backend API]
    API --> State[Persisted server state]
    State --> UI
```

## UI files in workspace (first 60)

- `frontend/app/onboarding/api.js`
- `frontend/app/onboarding/index.html`
- `frontend/app/onboarding/role-activation.css`
- `frontend/app/onboarding/role-activation.html`
- `frontend/app/onboarding/role-activation.js`
- `frontend/app/onboarding/script.js`
- `frontend/app/onboarding/style.css`
- `frontend/app/onboarding/verification.css`
- `frontend/app/onboarding/verification.html`
- `frontend/app/onboarding/verification.js`

## Related test files

- No filename-matched frontend test files; shared tests may still cover this workspace.

## Improved enterprise UI flow

**Target work:** Provide resumable accessible flows, verification feedback, clear consent, progressive data capture and deterministic retry.

```mermaid
flowchart LR
    Person[New candidate or employer] --> Route[Owned route + deep-link contract]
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
