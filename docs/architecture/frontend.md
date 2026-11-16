# Frontend architecture

## Implementations

The frontend is hybrid. `frontend/src/` contains React 19, TypeScript, React Router and Vite code. `frontend/auth/` contains static HTML/CSS/JavaScript flows such as login, registration, password reset, OAuth callback, device trust and two-factor authentication. `frontend/app/` contains many static app and operator pages with adjacent JavaScript/CSS/API modules. Shared browser clients exist under `frontend/js/core/`.

## Routes and navigation

`frontend/src/app/routes.tsx` defines public landing routes and redirects authentication routes to static pages. It includes pricing, organization, company registration, contact, careers, blog, guides, help center, templates, trust center, system status, privacy, terms, and data policy. The fallback redirects to `/`. This file does not establish the complete static `frontend/app/` route map.

## API and state

API client implementations include `frontend/src/core/api/client.ts`, `frontend/js/core/api.js`, and `api-client.js`. Feature folders also contain endpoint modules. Exact token storage/refresh semantics, page role gating, form validation, and loading/empty/error/success states were not exhaustively audited. Avoid assuming a hidden control is backed by server authorization.

## Responsive/accessibility status

Responsive CSS and accessibility-related JavaScript/assets exist. No browser or accessibility audit was run; conformance is UNKNOWN.
