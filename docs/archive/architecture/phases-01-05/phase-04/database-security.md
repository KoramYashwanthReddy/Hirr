# Module 04: Database Security

## Current configuration findings

| Component | Static configuration | Security/ownership assessment |
|---|---|---|
| Monolith | Environment-driven PostgreSQL URL; default port 5432; username defaults to `postgres`; password is read from environment. Base profile validates Hibernate mappings but has SQL initialization enabled for `schema.sql`. Production/staging disable SQL initialization and use validation. | No dedicated least-privilege application/migration roles are defined in repository DDL. The default username is broader than a runtime role should be. Active credentials and database identity were not inspected. |
| Microservices Compose database | One `hyrrapp_services` database, exposed on host port 5433/container port 5432. Core backend, billing, and notification Compose services receive the same PostgreSQL username/database configuration. | Shared superuser-style access is not database-per-service isolation. No per-service users, grants, schema ownership, or connection quotas are declared. Compose was not started. |
| Service application defaults | Most service datasource defaults point to separate in-memory H2 databases, with service-specific environment override keys. Some services default to `ddl-auto: update`; some load `schema.sql`. | These defaults do not configure production PostgreSQL isolation. Any runtime override must set a matching PostgreSQL driver/profile as well as URL and credentials. Actual deployed profiles were not verified. |
| Tests | Root and service test profiles declare H2 in-memory URLs; several use `create-drop` against those named in-memory databases. Root test SQL initialization is disabled. | These settings are safe for the inspected tests when the test profile is active. PostgreSQL parity is not established by H2. No PostgreSQL integration/migration test ran in this task. |

Compose also contains a development password fallback. Its value is intentionally not reproduced here. Remove such defaults from shared or production execution paths and require a secret source before deployment; Module 7 owns centralized configuration/secret management.

## Credential and privilege model

The target model should separate:

* A runtime role with only the CRUD privileges needed for the tables owned by one service.
* A migration role that can apply that service's versioned schema changes, used only by deployment/migration jobs.
* A read-only reporting role only where a reviewed use case requires it.
* An administrative role held outside application containers.

Do not create these roles or alter privileges in an unknown PostgreSQL environment. No `CREATE ROLE`, `GRANT`, or `REVOKE` definitions were found in the inspected SQL/config. Do not pass superuser credentials to service runtime containers. Keep database secrets in environment/secret-manager injection, not Java, frontend assets, or reports.

## Cross-service access rules

The target rule is one authoritative writer per mutable table. Other services should use owner APIs/events or explicitly governed read projections; they must not get direct grants to owner-private tables. Current monolith in-process repositories and shared Compose credentials violate that target. The ownership registry is not an access-control boundary: it contains 33 descriptors, has no ordinary repository write interception found, and returns permission for unknown tables. Service SQL schemas are unqualified and no active schema/search-path enforcement was found.

## Recovery script caution

`scripts/recovery/verify-integrity.ps1` includes `UPDATE` statements and is not read-only. `scripts/recovery/restore-database.ps1` invokes `pg_restore --clean` when not in dry-run mode. Both scripts contain safeguards, including rejection of port 5432 and an explicit isolation switch for restore, but they do not verify a database's real identity or establish that arbitrary targets are disposable. Neither script was run. Treat them as operationally dangerous until their target-verification and approval process is reviewed.

## Implemented versus proposed

Implemented evidence is limited to environment-variable datasource wiring, H2 test defaults, a test helper that blocks localhost port 5432 and the `hyrrapp` database name, and static ownership metadata. Per-service PostgreSQL roles, separate databases, migration credentials, schema privileges, TLS policy, runtime write enforcement, and secret centralization remain proposed/not verified.
