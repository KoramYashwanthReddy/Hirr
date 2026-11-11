# Resume intelligence UI

## Current UI references

- `frontend\app\user\resume-intelligence\resume-intelligence.js`
- `frontend\app\user\resume-intelligence\resume-intelligence.html`
- `frontend\app\user\resume-intelligence\resume-intelligence.css`
- `frontend\app\user\resume-intelligence\resume-intelligence.api.js`
- `frontend\app\user\resume-builder\resume-builder.js`
- `frontend\app\user\resume-builder\resume-builder.html`
- `frontend\app\user\resume-builder\resume-builder.css`
- `frontend\app\user\resume-builder\index.html`
- `frontend\app\user\referral-resume-completeness\referral-resume-completeness.js`
- `frontend\app\user\referral-resume-completeness\referral-resume-completeness.html`
- `frontend\app\user\referral-resume-completeness\referral-resume-completeness.css`
- `frontend\app\user\referral-resume-completeness\referral-resume-completeness.api.js`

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
    Client --> Endpoint[Backend entry: ResumeJobAlignmentController]
    Endpoint --> Response[Persisted result or actionable error]
    Response --> State[Update page state]
    State --> Person
```

### UI entry points found

  - `frontend/app/admin/resume-monitoring/resume-monitoring.js`
  - `frontend/app/admin/resume-monitoring/resume-monitoring.html`
  - `frontend/app/admin/resume-monitoring/resume-monitoring.css`
  - `frontend/app/admin/resume-monitoring/resume-monitoring.api.js`
  - `frontend/app/admin/resume-intelligence/resume-intelligence.js`

Show loading, empty, success, and error states. Keep access decisions on the backend, include authenticated tenant context, and render only validated response data. If a page path is not listed, trace the API caller from the owning workspace before changing behavior.

