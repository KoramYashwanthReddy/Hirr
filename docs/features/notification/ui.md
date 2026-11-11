# Notification UI

## Current UI references

- `frontend\app\user\jobs\job-alerts-modal\job-alerts-modal.js`
- `frontend\app\user\jobs\job-alerts-modal\job-alerts-modal.html`
- `frontend\app\user\jobs\job-alerts-modal\job-alerts-modal.css`
- `frontend\app\user\jobs\edit-job-alert-modal\edit-job-alert-modal.js`
- `frontend\app\user\jobs\edit-job-alert-modal\edit-job-alert-modal.html`
- `frontend\app\user\jobs\edit-job-alert-modal\edit-job-alert-modal.css`
- `frontend\app\admin\referral\email-screening.html`
- `frontend\app\admin\referral\email-screening.css`
- `frontend\app\admin\referral\email-screening.api.js`
- `frontend\app\admin\referral\email-screening.js`
- `frontend\app\superadmin\email-template-studio\style.css`
- `frontend\app\superadmin\email-template-studio\script.js`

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
    Client --> Endpoint[Backend entry: AdminNotificationDeliveryController]
    Endpoint --> Response[Persisted result or actionable error]
    Response --> State[Update page state]
    State --> Person
```

### UI entry points found

  - `frontend/app/user/notifications/notifications.js`
  - `frontend/app/hiring-manager/notifications/index.html`
  - `frontend/app/user/notifications/notifications.html`
  - `frontend/app/user/notifications/notifications.css`
  - `frontend/app/user/notifications/notifications.api.js`
  - `frontend/app/user/notifications/index.html`

Show loading, empty, success, and error states. Keep access decisions on the backend, include authenticated tenant context, and render only validated response data. If a page path is not listed, trace the API caller from the owning workspace before changing behavior.

