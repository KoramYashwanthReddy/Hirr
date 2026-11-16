# Verification record

Date: 2026-11-16.

## Repository inspection

Inspected Maven manifests, application configuration keys (without secret values), Spring security configuration, module/controller/entity file inventories, frontend manifest and React routes, SQL schema/migration file inventory, and test file inventories. Git working tree was already modified at start, including files outside `docs/`.

## Commands and results

| Check | Result |
|---|---|
| `git status --short` | Changes existed before documentation replacement; all non-`docs/` files preserved. |
| Java/test/controller/entity/migration inventory using `rg --files` | 10,310 Java files in `src/main/java`; 1,244 test/resource files under `src/test`; 648 controller files; 779 entity files; 367 manual SQL files. Counts are path based. |
| SQL schema text scan | 480 `CREATE TABLE` statements; 468 distinct textual names. Static count only. |
| Frontend test inventory | 392 files matched in `frontend/tests` by test/spec filename pattern; files are JavaScript test assets. |
| `./mvnw.cmd test` | Main compilation completed (10,310 sources); test compilation started (1,243 sources). Interrupted before test execution due to sustained high memory use/duration; exit 1 from interruption. Backend tests NOT_RUN. |
| `npm.cmd test` from `frontend/` | EXIT 1; 3,844 tests, 2,096 passed, 1,748 failed. |
| Frontend build/browser E2E | NOT_RUN |
| DB migration execution / integration | NOT_RUN |
| Mermaid / PlantUML parser | NOT_RUN; parser availability not established. |

## Frontend failure examples

The test runner reports missing expected assets under paths such as `frontend/app/user/help/help.html` and frontend architecture support files; some migration checks also report required scripts absent at expected names/paths. These observations identify failing assertions, not yet verified root causes. No application code was changed to satisfy tests. Existing generated `target/` artifacts are not treated as current test evidence.

Maven also emitted deprecation warnings for `EnvironmentPostProcessor` and `GenericJackson2JsonRedisSerializer`, plus unchecked-operation notices. These are compile warnings, not test failures. Existing generated `target/surefire-reports` are not attributed to the interrupted run.
