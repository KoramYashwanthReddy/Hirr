# Recommendation UI

## Current UI references

- `frontend\app\admin\recommendations\recommendation-config.js`
- `frontend\app\admin\recommendations\recommendation-config.css`
- `frontend\app\admin\recommendations\index.html`
- `frontend\app\user\profile\recommendation-modal\recommendation-modal.js`
- `frontend\app\user\profile\recommendation-modal\recommendation-modal.html`
- `frontend\app\user\profile\recommendation-modal\recommendation-modal.css`
- `frontend\app\user\profile\recommendation-modal\recommendation-modal.api.js`
- `frontend\app\user\dashboard\candidate-recommendations.js`
- `frontend\app\user\settings\forms\recommendation-preferences\recommendation-preferences.js`
- `frontend\app\user\settings\forms\recommendation-preferences\recommendation-preferences.html`
- `frontend\app\user\settings\forms\recommendation-preferences\recommendation-preferences.css`
- `frontend\app\superadmin\recommendation-governance\recommendation-governance.js`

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
    Client --> Endpoint[Backend entry: RecommendationRankingController]
    Endpoint --> Response[Persisted result or actionable error]
    Response --> State[Update page state]
    State --> Person
```

### UI entry points found

  - `frontend/app/user/dashboard/candidate-recommendations.js`
  - `frontend/app/user/profile/recommendation-modal/recommendation-modal.js`
  - `frontend/app/user/profile/recommendation-modal/recommendation-modal.html`
  - `frontend/app/user/profile/recommendation-modal/recommendation-modal.css`
  - `frontend/app/user/profile/recommendation-modal/recommendation-modal.api.js`

Show loading, empty, success, and error states. Keep access decisions on the backend, include authenticated tenant context, and render only validated response data. If a page path is not listed, trace the API caller from the owning workspace before changing behavior.

