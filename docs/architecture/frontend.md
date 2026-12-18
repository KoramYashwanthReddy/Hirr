# Frontend Architecture

## Hybrid surfaces (verified 2026-12-19)

HirrApp maintains two browser UI surfaces under `frontend/` (`frontend/package.json`):

1. **React + TypeScript + Vite SPA (`frontend/src/`):**
   - Stack: React `19.0.0`, React Router DOM `7.1.5`, TypeScript `5.7.3`, Vite `6.1.0`, Tailwind CSS `4.3.5`, `lucide-react`.
   - `6` feature directories under `frontend/src/features/`: `auth`, `errors`, `landing`, `onboarding`, `roles`, `welcome`.
   - Routes defined in `frontend/src/app/routes.tsx`.
2. **Legacy Role Workspaces & Auth Pages (`frontend/app/`, `frontend/auth/`, `frontend/js/`):**
   - `6` workspace directories under `frontend/app/`: `admin`, `common`, `individual-poster`, `integrations`, `superadmin`, `user`.
   - Static auth flows under `frontend/auth/` and shared browser clients under `frontend/js/core/`.

## API, state & security boundaries

- API clients include `frontend/src/core[api-route-redacted]` and `frontend/js/core/api.js`.
- Authentication, role permissions, and `X-Company-ID` tenant isolation are enforced by backend policies; client-side route guards and hidden controls are UX-only.

## Testing & build

- `frontend/tests/` contains **420** `.mjs` test files executed via `npm --prefix frontend test` (`node --test frontend/tests/*.test.mjs`) plus `frontend/tests/browser-e2e.mjs`.
- Production bundle builds via `npm --prefix frontend run build` (`tsc -b && vite build && node scripts/sync-build.mjs`).
