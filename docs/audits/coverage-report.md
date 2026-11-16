# Final documentation coverage and replacement report

Audit date: 2026-11-16.

## Inventories

| Measure | Actual count | Basis |
|---|---:|---|
| Markdown files | 4,134 | Recursive count under `docs/` |
| PlantUML files | 986 | Recursive count under `docs/` |
| Total documentation files | 5,120 | Markdown + PlantUML |
| Backend module folders | 45 | Top-level package folders under `src/main/java/com/hyrrapp/modules/` |
| Controller-backed capability folders | 43 | Backend module packages containing at least one controller file |
| Canonical global roles | 22 | `modules/auth/entity/Role.java` enum values |
| Feature-role workflow folders | 184 | Literal `hasRole`/`hasAnyRole` values found in controller-backed feature packages |
| Module-role workflow folders | 184 | Literal `hasRole`/`hasAnyRole` values found in backend module controllers |
| All role workflow folders | 368 | Sum of feature-role and module-role folders |
| UML diagrams | 986 | All PlantUML files, including role-specific sequence sources |
| Mermaid diagrams | 547 | Count of fenced `mermaid` blocks in Markdown |
| API mapping annotation source lines | 5,892 | `rg -n` static result in backend controllers; not unique endpoints |
| Unique API endpoints | UNKNOWN | Class/method mappings not normalized into a route table |
| Entity-named files | 779 | `*Entity.java` path count under module packages |
| Distinct schema table names | 468 | Static text extraction from `db/schema.sql`; not live DB |

Each role workflow folder has exactly the five prescribed files. Role combinations describe literal annotation references only; a complete role-to-resource permission matrix remains UNVERIFIED.

## Structural validation

| Check | Result |
|---|---|
| Permitted extensions only (`.md`, `.puml`) | PASS |
| Prohibited visual assets under `docs/` | None found |
| Subfolders with more than five direct files | 0 |
| Role folders not containing exactly five required files | 0 |
| Empty documentation folders | 0 |
| Broken relative Markdown links | 0 |
| PlantUML syntax parser | NOT_RUN (tool unavailable on PATH) |
| Mermaid syntax parser | NOT_RUN (tool availability not established) |

## Existing documentation replacement

The pre-replacement inventory contained 854 files under `docs/`. After source inspection, all existing contents were removed and a new docs-only system was generated. The final tree contains 5,120 files. Some canonical paths were reused; therefore the 854 old files are reported as old contents removed, not as 854 net Git deletions. The exact count of prior directory paths was not preserved in the initial inventory. No documentation-format assets were retained.

## Scope and completeness

All 45 backend package boundaries and all 43 controller-backed package capability candidates have index pages. The module pages provide static evidence counts and source samples. Workflow, endpoint-to-DTO contracts, relationship diagrams, live integrations, production configuration, tenant ownership, and test behavior are explicitly marked UNVERIFIED where they were not traced or executed. This evidence boundary is material: a complete behavioral application audit is not established by the inventory alone.

## Changes outside `docs/`

No application source, configuration or tests were changed for this task. The accidentally created top-level `quality/` directory was moved into `docs/quality/` and removed from the repository root. Remaining non-`docs/` Git changes match the pre-existing working-tree changes observed before the audit.

See [audit register](README.md) and [verification record](verification.md).

