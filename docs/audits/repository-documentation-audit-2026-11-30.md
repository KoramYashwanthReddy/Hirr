# Repository documentation audit — 2026-11-30

## Scope and method

This audit compared documentation indexes and claims with the checked-out repository tree. It used path inventories and targeted text inspection; it did not modify source code, run the application, connect to PostgreSQL/Redis, or certify runtime behavior.

The audit intentionally preserved the pre-existing dirty worktree. Existing changes outside the documentation files updated by this task were not reverted or reformatted.

## Current inventory

| Area | Static count | Evidence |
|---|---:|---|
| Markdown documentation | 4,144 | `rg --files docs -g '*.md'` |
| PlantUML diagrams | 986 | `rg --files docs -g '*.puml'` |
| Java source files | 13,527 | `rg --files src services -g '*.java'` |
| Controller-annotated Java files | 776 | `rg -l '(@RestController|@Controller)' src services -g '*.java'` |
| Entity-annotated Java files | 1,251 | `rg -l '@Entity' src services -g '*.java'` |
| Backend test files | 1,489 | `rg --files src services -g '*Test.java'` |
| Frontend test files | 399 | `rg --files frontend/tests -g '*.test.mjs'` |
| Core module packages | 46 | directories under `src/main/java/com/hyrrapp/modules` |
| Service directories | 17 | directories under `services/` |
| Manual SQL files | 382 | files under `src/main/resources/db/manual` |
| Root versioned SQL migrations | 5 | files under `src/main/resources/db/migration` |

Counts are reproducible inventories, not quality or execution guarantees.

## Documentation drift corrected

- Updated the documentation root date and added explicit maintenance/evidence rules.
- Added this audit record to the documentation index.
- Corrected the architecture index from 43 to 46 core module packages.
- Corrected the database inventory narrative to reflect the current manual SQL and root migration counts and the current Flyway dependencies in `pom.xml`.
- Corrected the quality index test inventory and removed stale historical execution results from the current status section.
- Corrected root README links that pointed to missing architecture, operations, and quality paths.

## Remaining documentation risks

- The repository contains thousands of module, feature, diagram, and audit pages. Their detailed claims require ownership-by-ownership reconciliation against controllers, services, repositories, configuration, migrations, and tests; this audit does not claim that every page is behaviorally current.
- File presence does not prove that a service is deployed, a migration is executed, an endpoint is authorized correctly, or a test passes.
- The root and service deployment profiles must be documented separately because the Maven service reactor and core application are distinct execution shapes.
- Any future generated documentation should record its source commit/date and should not overwrite manually maintained audit findings.

## Verification limits for this task

- The repository audit Python scripts were not executable because `python.exe` was unavailable in the environment.
- Backend tests, service-reactor tests, frontend tests, frontend build, browser E2E, database integration, and deployment checks were not run during this documentation-only pass.
- No credentials, `.env` values, production PII, or external service data were read.

## Maintenance commands

Run these from the repository root when refreshing this report:

```powershell
rg --files docs -g '*.md' -g '*.puml'
rg --files src services -g '*.java'
rg --files src/main/resources/db/manual -g '*.sql'
rg --files src/main/resources/db/migration -g '*.sql'
```
