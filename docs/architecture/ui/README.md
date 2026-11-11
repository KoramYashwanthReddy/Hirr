# UI architecture

## Current structure

Role workspaces live under `frontend/app`; shared browser utilities and request clients live under `frontend/js`; authentication pages live under `frontend/auth`; and a Vite/TypeScript application lives under `frontend/src`. These are separate implementation surfaces and should not be assumed to share routing or state.

## Workspace map

| Workspace | Source |
|---|---|
| User/candidate | `frontend/app/user` |
| Recruiter | `frontend/app/recruiter` |
| Company owner | `frontend/app/company-owner` |
| Company admin | `frontend/app/company-admin` |
| Hiring manager | `frontend/app/hiring-manager` |
| Interviewer | `frontend/app/interviewer` |
| Individual poster | `frontend/app/individual-poster` |
| Platform admin | `frontend/app/admin` |
| Superadmin | `frontend/app/superadmin` |
| Integrations | `frontend/app/integrations` |
| Onboarding | `frontend/app/onboarding` |

## API access

Shared clients exist in `frontend/js/api` and `frontend/js/core`, alongside workspace wrappers. New code should use the supported shared client for authentication, error normalization, correlation, upload/download, cancellation, and safe retries. Do not add another auth store or transport without a migration plan.

## Rendering and accessibility

Treat API responses, URL parameters, imported files, and rich text as untrusted. Escape values at HTML sinks or use DOM text APIs. Interactive flows need keyboard operation, visible focus, labels, responsive layouts, and loading/empty/error states.

## UI security

- Backend authorization is authoritative; hiding a button is not access control.
- Never embed privileged credentials in browser assets.
- Keep long-lived secrets out of browser storage.
- Validate URL protocols and narrow external origins.
- Keep CSP aligned with actual, reviewed providers.

## Improvement direction

Define route ownership between static workspaces and the Vite app. Standardize shared design, accessibility, and API contracts. Migrate incrementally, verifying deep links, role navigation, authentication, and error states before retiring a legacy route.

For complete user journeys across roles and services, see the [end-to-end application flow](../application-flow.md).


## User journeys

See [end-to-end application flow](../application-flow.md) for candidate, employer, recruiter, billing, and shared request lifecycles. See [integration flows](../integration-flows.md) for OAuth, webhook, and synchronization interactions with UI entry points.
