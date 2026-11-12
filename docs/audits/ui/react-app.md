# React/Vite application audit

**Source scope:** `frontend/src/`, Vite config, TypeScript config, package scripts.  
**Current flow:** React entry and routes render the Vite surface; actual production route ownership versus static `frontend/app/` workspaces is not established by source presence alone.  
**Tests:** `frontend/tests/` includes UI test files; identify React-specific coverage and run the production build in CI before claiming route readiness.

```mermaid
flowchart LR
    Browser[Browser route] --> Vite[React / TypeScript entry]
    Vite --> Router[React Router route]
    Router --> Page[Feature page/component]
    Page --> API[Shared API client or direct transport]
    API --> Backend[Backend API]
```

## Improved target flow

```mermaid
flowchart LR
    Browser[Deep link / refresh] --> Route[Single route ownership map]
    Route --> Auth[Shared identity, session and role context]
    Auth --> Page[Accessible typed feature screen]
    Page --> Client[Approved client, cancel/correlation/error policy]
    Client --> API[Versioned and authorized backend contract]
    API --> State[Persisted truth]
    State --> Page
    Page --> Browser[Loading / empty / error / success]
```

## Audit and implementation checklist

- Inventory all route paths and decide which live in React versus static workspaces; prevent conflicting routes and auth stores.
- Confirm built assets and deep links are served by Nginx, API proxy paths are correct, and browser history refresh works.
- Standardize typed API contracts and error states without adding an unapproved state, router, UI or transport library.
- Verify keyboard/focus/labels/contrast/mobile/reduced-motion and safe rich-text/URL handling.
- Require reproducible `npm ci`, type-check/build, component tests and real-browser critical journeys.
