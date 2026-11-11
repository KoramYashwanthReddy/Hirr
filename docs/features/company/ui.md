# Company UI

## Current UI references

- `frontend\app\user\view-company\view-company.js`
- `frontend\app\user\view-company\view-company.html`
- `frontend\app\user\view-company\view-company.css`
- `frontend\app\user\view-company\view-company.api.js`
- `frontend\app\user\view-company\tabs\life\life.js`
- `frontend\app\user\view-company\tabs\life\life.html`
- `frontend\app\user\view-company\tabs\life\life.css`
- `frontend\app\user\view-company\tabs\jobs\jobs.js`
- `frontend\app\user\view-company\tabs\jobs\jobs.html`
- `frontend\app\user\view-company\tabs\jobs\jobs.css`
- `frontend\app\user\view-company\tabs\about\about.js`
- `frontend\app\user\view-company\tabs\about\about.html`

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
    Client --> Endpoint[Backend entry: CompanyRegistrationController]
    Endpoint --> Response[Persisted result or actionable error]
    Response --> State[Update page state]
    State --> Person
```

### UI entry points found

  - `frontend/app/company-owner/verification/verification.js`
  - `frontend/app/user/view-company/view-company.js`
  - `frontend/app/user/view-company/view-company.html`
  - `frontend/app/user/view-company/view-company.css`
  - `frontend/app/user/view-company/view-company.api.js`
  - `frontend/app/user/view-company/tabs/life/life.js`

Show loading, empty, success, and error states. Keep access decisions on the backend, include authenticated tenant context, and render only validated response data. If a page path is not listed, trace the API caller from the owning workspace before changing behavior.

