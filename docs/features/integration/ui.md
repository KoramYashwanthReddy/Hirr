# Integration UI

## Current UI references

- `frontend\app\user\webhooks\style.css`
- `frontend\app\user\webhooks\script.js`
- `frontend\app\user\webhooks\index.html`
- `frontend\app\user\webhooks\api.js`
- `frontend\app\admin\integrations\style.css`
- `frontend\app\admin\integrations\script.js`
- `frontend\app\admin\integrations\index.html`
- `frontend\app\admin\integrations\api.js`
- `frontend\app\superadmin\integrations\style.css`
- `frontend\app\superadmin\integrations\script.js`
- `frontend\app\superadmin\integrations\index.html`
- `frontend\app\superadmin\integrations\api.js`

The product uses role workspaces under frontend/app, shared client code under frontend/js, and a TypeScript/Vite surface under frontend/src. A path match is only a navigation aid; confirm the actual route and API call before changing behavior.

## User experience requirements

- Show loading, empty, success, and actionable error states.
- Preserve the current user's role and tenant scope in navigation and request context.
- Keep permissions enforced by the backend; UI visibility is not authorization.
- Escape untrusted text and avoid inserting provider or user data into raw HTML.
- Provide keyboard access, visible focus, accessible labels, and responsive layouts.

## UI delivery example

Before changing a workflow, capture its current route, role, API request, and empty/error states. Implement the UI change using the shared API client, then verify keyboard interaction and the unauthorized response path.

## Feature interaction flow

```mermaid
flowchart LR
    Person[User with the correct role] --> Page[Feature screen/component]
    Page --> Wrapper[Feature API wrapper]
    Wrapper --> Client[Shared HTTP/auth client]
    Client --> Endpoint[Backend entry: IntegrationOAuthController]
    Endpoint --> Response[Persisted result or actionable error]
    Response --> State[Update page state]
    State --> Person
```

### UI entry points found

  - `frontend/app/integrations/index.html`
  - `frontend/app/integrations/ui/integration-design-system.css`
  - `frontend/app/integrations/ui/integration-components.js`
  - `frontend/app/integrations/script.js`
  - `frontend/app/integrations/readiness/style.css`
  - `frontend/app/integrations/readiness/script.js`

Show loading, empty, success, and error states. Keep access decisions on the backend, include authenticated tenant context, and render only validated response data. If a page path is not listed, trace the API caller from the owning workspace before changing behavior.

## Administrator journey

1. Open the provider catalog and compare supported operations and required scopes.
2. Create an integration instance for the selected company/user scope and validate its configuration.
3. Start the provider authorization flow and complete consent in the provider's own page.
4. Return to the application and show a connected state using safe account metadata; never show stored access or refresh tokens.
5. Start a supported sync and follow its queued/running/succeeded/partial/failed state, including per-record conflicts.
6. Review health, alerts, and audit history. Offer retry, reauthorization, or disconnect only when the backend confirms the operation is allowed.

The UI should distinguish “connected” from “synchronized”: a valid credential does not prove that the latest data sync completed.

