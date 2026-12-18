# Test Inventory (Updated 2026-12-19)

| Area | Evidence | Inventory (2026-12-19) | Execution status |
| --- | --- | ---: | --- |
| Backend (Core Monolith) | `src/test/java`, Maven/Surefire | `1,385` `.java` test files | Partial (`25` SSRF/webhook tests passed `2026-12-19`; full gate requires local run) |
| Frontend (Contract/Unit) | `frontend/tests`, Node built-in test runner | `420` `.mjs` files | `NOT_RUN` in current pass |
| Browser end-to-end | `frontend/tests/browser-e2e.mjs` | `1` entry script | `NOT_RUN` |
| Performance | `performance-tests/husp/module-46/` | `1` file | `NOT_RUN` |
| Database migrations | `src/main/resources/db/migration/` (`67`) + `db/manual/` (`385`) | `452` SQL files | `NOT_RUN` against live PostgreSQL in current pass |

Counts reflect verified file inventories as of `2026-12-19`. See [verification-checklist.md](verification-checklist.md) and [verification record](../audits/verification.md).
