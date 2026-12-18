# Quality and tests

## Test assets found

- Backend: Maven tests under `src/test/java` and `services/*/src/test/java`; `1,385` `.java` test files in `src/test/java` (verified 2026-12-19).
- Frontend: Node test runner declared in `frontend/package.json`; `420` `.mjs` files under `frontend/tests` (verified 2026-12-19).
- Browser E2E script: `frontend/tests/browser-e2e.mjs`; command declared as `npm run test:e2e`.
- Performance: `performance-tests/` exists and contains one tracked file by path inventory.
- Root Maven POM includes Spring Boot test dependencies, Surefire, and Testcontainers PostgreSQL dependencies.

## Execution status

No backend or frontend test result is asserted by this documentation audit. The commands below are the canonical verification commands; run them in the current checkout and record the date, exit code, environment, and any external-service prerequisites in [the verification record](../audits/verification.md). See also the [non-Docker monolith verification checklist](verification-checklist.md).

## Reproducible commands

- Backend suite: `./mvnw test` (Windows wrapper: `mvnw.cmd test`).
- Service reactor suite: `./mvnw -f services/pom.xml test` (Windows wrapper: `mvnw.cmd -f services/pom.xml test`).
- Frontend suite: from `frontend/`, `npm test`.
- Frontend build: from `frontend/`, `npm run build`.
- Browser E2E: from `frontend/`, `npm run test:e2e` (browser/runtime prerequisites unknown).

Record environment, command, exit code, date, and external-service prerequisites before changing any result to verified.
