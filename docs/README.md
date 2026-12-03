# HirrApp repository documentation

This is the repository's sole documentation root. It describes the checked-out source as inspected on 2026-11-30. Findings use repository-relative evidence and distinguish static source inspection from executed verification. The current inventory contains 4,144 Markdown files and 986 PlantUML files under `docs/`; many feature/module pages are generated or historical and must not be treated as runtime proof.

## Start here

- [Architecture](architecture/README.md): runtime shape, code boundaries, data, security and integrations.
- [Features](features/README.md): capabilities surfaced by backend controllers and frontend routes.
- [Modules](modules/README.md): backend module packages and evidence inventory.
- [Requirements and traceability](requirements/README.md): source-backed capabilities, roles and acceptance criteria.
- [Audits](audits/README.md): findings, confidence and verification status.
- [Quality](quality/README.md): tests found and commands/results.
- [Operations](operations/README.md): configuration, build and deployment evidence.
- [Standards](standards/README.md): evidence and status conventions used here.
- [Glossary](glossary.md): repository terms.
- [Documentation audit](audits/repository-documentation-audit-2026-11-30.md): current inventory, drift findings, and verification limits.

## Evidence boundary

Static counts and inventories are reproducible repository observations. A controller, entity, migration file, or test file proves that an artifact exists; it does not prove that a complete workflow works. Role combinations, end-to-end UX states, production deployment outcomes, runtime integration behavior, and full data relationships remain unverified unless linked to execution evidence. See [audit limits](audits/README.md).

## Documentation maintenance rules

- Source code, configuration, migrations, and CI definitions are authoritative for implementation claims.
- A document must label static inspection, executed verification, and unverified assumptions separately.
- Update the owning index when adding or removing a feature, module, service, route, migration family, or verification command.
- Do not describe a test, migration, service, or security control as working solely because a file or class exists.
- Do not copy secrets, credentials, production identifiers, or private customer data into documentation.
