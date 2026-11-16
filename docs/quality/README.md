# Quality and tests

## Test assets found

- Backend: Maven tests under `src/test/java`; 1,238 `*Test.java` files found by filename scan.
- Frontend: Node test runner declared in `frontend/package.json`; 392 test/spec-named files under `frontend/tests`.
- Browser E2E script: `frontend/tests/browser-e2e.mjs`; command declared as `npm run test:e2e`.
- Performance: `performance-tests/` exists and contains one tracked file by path inventory.
- Root Maven POM includes Spring Boot test dependencies, Surefire and Testcontainers PostgreSQL dependencies.

## Execution status

Frontend tests were executed on 2026-11-16 with `npm.cmd test`: **3,844 tests; 2,096 passed; 1,748 failed; exit code 1**. Representative failures include expected HTML/JS/API files not found at referenced paths, architecture governance assets missing, and migration/schema expectations. See [verification record](../audits/verification.md).

Maven main-source compilation completed, then test-source compilation began for 1,243 sources. The process was interrupted before test execution due to sustained high memory use and duration. Backend test result is **NOT_RUN** (compile/test phase interrupted; no Surefire result from this run). Browser E2E, frontend build, DB integration and performance commands were not run.

## Reproducible commands

- Backend suite: `./mvnw test` (Windows wrapper: `mvnw.cmd test`).
- Frontend suite: from `frontend/`, `npm test`.
- Frontend build: from `frontend/`, `npm run build`.
- Browser E2E: from `frontend/`, `npm run test:e2e` (browser/runtime prerequisites unknown).

Record environment, command, exit code and date before changing status to verified.
