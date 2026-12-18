# Database Architecture

> **Updated 2026-12-19:** Reconciled against `pom.xml`, `src/main/resources/application.yaml`, `src/main/resources/db/`, and `services/`.

## Configured store & JPA settings

The core application uses **PostgreSQL 16** (`org.postgresql.Driver`) with HikariCP (`maximum-pool-size: 20`, `minimum-idle: 5`) and Spring Data JPA / Hibernate (`src/main/resources/application.yaml`):
- `spring.jpa.hibernate.ddl-auto`: `${SPRING_JPA_HIBERNATE_DDL_AUTO:validate}` (safe validation default; never auto-mutates schema by default).
- `spring.jpa.open-in-view`: `false` (prevents lazy-loading N+1 queries during HTTP view rendering).
- `spring.sql.init.mode`: `${SPRING_SQL_INIT_MODE:never}` (`schema-locations: classpath:db/schema.sql`, delimiter `^^^`).
- `spring.flyway.enabled`: `${FLYWAY_ENABLED:true}` (`locations: classpath:db/migration`, `baseline-on-migrate: true`, `baseline-version: 1`, `validate-on-migrate: true`).

## Migrations & SQL artifacts (source-defined inventory)

| Artifact Location | Count (2026-12-19) | Role & Governance | Status |
| --- | --- | --- | --- |
| `src/main/resources/db/migration/` | `67` `.sql` files (`V1__core_schema_baseline.sql` through `V1_66__webauthn_attestation.sql`) | Primary Flyway-managed versioned migrations (`spring-boot-starter-flyway` + `flyway-database-postgresql` in `pom.xml`) | `IMPLEMENTED_UNVERIFIED` (requires live PostgreSQL execution) |
| `src/main/resources/db/manual/` | `385` `.sql` files | Historical/manual SQL scripts; not automatically executed by Flyway | `IMPLEMENTED_UNVERIFIED` |
| `src/main/resources/db/schema.sql` | Baseline DDL (`^^^`-delimited) | Reference baseline schema (`spring.sql.init.mode: never` by default) | `IMPLEMENTED_UNVERIFIED` |
| `services/*/src/main/resources/db/migration/` | Per-service migrations | Governed by `services/DATABASE_MIGRATION_GOVERNANCE.md` (single-writer schema ownership) | `IMPLEMENTED_UNVERIFIED` |

> **Source vs. Live Database Boundary:** File and `CREATE TABLE` counts reflect source-defined SQL artifacts only. Live database table counts, row counts, and Flyway `flyway_schema_history` state must be verified against the target PostgreSQL instance.

## Entity model & domain ownership

- `src/main/java` contains **883** `*Entity.java` files across domain and common packages. Entity count does not equal table count (embeddables, inheritance, and shared tables exist).
- Core multi-tenant tables include `users`, `companies`, `company_members`, `auth_refresh_tokens`, `auth_trusted_devices`, `external_identities`, `iam_*` tables, `jobs`, `applications`, `interviews`, `referrals`, and `support_tickets`.
- See [Core Domain ER Diagram](../diagrams/domain-er-core.puml) and [Data & Migration Audit](../../audits/data-and-migrations.md).
