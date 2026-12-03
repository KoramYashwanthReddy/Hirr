# HirrApp Enterprise Readiness Audit

Date: 2026-11-28

## Current rating

**5.3/10 — C+ — not approved for unrestricted enterprise production.**

The previously stated **8.9/10 (A-) rating is not supported by the current repository evidence**. The rating is based on observed implementation and verification results, not on the number of modules or test files present.

## Remediations completed in this audit pass

- SCIM list, get, patch, and provisioning operations are company-membership scoped.
- SCIM provisioning no longer changes the global `User` record when synchronizing an existing user for one company.
- SSO administration endpoints now require administrator-level authorities; auditor roles remain read-only.
- Credential changes increment the JWT credential version and revoke all refresh tokens.
- Production Redis in-memory fallback is disabled and rejected by startup validation.
- CSP no longer permits `unsafe-eval` or unrestricted HTTPS script/connect sources.
- Admin architecture-governance navigation and view registration were restored.
- Frontend test working-directory resolution was corrected.
- Support workspace Module 31/35 markup and schema-index parity gaps were corrected.

## Evidence

Passing checks:

- `git diff --check` — passed for the changed files.
- `npm.cmd --prefix frontend run build` — passed; TypeScript compilation and Vite production build completed.
- Focused frontend verification: architecture governance, React auth, and credits wallet — **32/32 passed**.
- Focused support workspace verification for Modules 31 and 35 — **24/24 passed**.
- System-admin React architecture/complexity verification — **7/7 passed**.
- Security/readiness slice for Modules 121–129 — **259/259 passed**.

Blocked or incomplete checks:

- Backend Maven `test-compile` could not resolve the Spring Boot parent/dependencies because the required artifacts were unavailable locally and network access was blocked.
- The full frontend suite was started but did not finish within the available execution window; it must be rerun to completion in CI or a stable local environment.
- No PostgreSQL, Redis, Docker, external identity provider, payment provider, or browser E2E environment was available for runtime verification.

## Remaining enterprise blockers

1. `SecurityConfig` still permits `unsafe-inline`; migrating legacy inline scripts to nonce/hash-based CSP is required for a strong XSS boundary.
2. Legacy frontend surfaces contain approximately 5,348 `innerHTML` assignments. Each data flow must be classified as trusted, escaped, or replaced with DOM APIs.
3. User identity fields such as email and phone remain plain database strings in parts of the model; PII encryption and key-management coverage is incomplete.
4. Database row-level security exists in selected historical/manual migrations but is not proven universal or active for every tenant-owned table.
5. Full controller-to-service-to-repository authorization, IDOR, concurrency, migration, backup/restore, load, and failure-mode verification remains incomplete across the entire repository.
6. The repository has extensive pre-existing worktree modifications; a clean baseline and CI run are required before attributing every failure to this audit pass.

## Rating basis

| Area | Assessment |
|---|---:|
| Authentication and session invalidation | 6.5/10 |
| Authorization and tenant isolation | 6.0/10 |
| Frontend/XSS security | 4.5/10 |
| Data protection and privacy | 4.0/10 |
| Reliability and production operations | 5.0/10 |
| Automated verification evidence | 4.5/10 |
| **Overall** | **5.3/10** |

This rating must be revised upward only after the remaining blockers are fixed and the backend, frontend, database, integration, and deployment gates pass from a clean worktree.
