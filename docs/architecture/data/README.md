# Database architecture

## Configured store

The main application config uses PostgreSQL and Spring Data JPA. The checked-in schema bootstrap uses `classpath:db/schema.sql`; SQL delimiter is configured as `^^^`. Hibernate DDL mode is environment-overridable and defaults to `update` in the main YAML.

## Baseline and manual SQL

The baseline schema has 480 textual `CREATE TABLE` statements and 468 distinct table names. The `db/manual/` directory has 367 SQL files. These counts do not represent a live schema. Root `pom.xml` has no Flyway/Liquibase dependency. Runtime discovery/execution of manual SQL is UNKNOWN. Existing source comments disagree on migration governance and must not be treated as runtime evidence.

## Entity model

There are 779 `*Entity.java` files under module packages. Entity file count does not equal table count; some entities may be embedded, nonpersistent, or map shared tables. A complete field, key, foreign-key, index and lifecycle map has not been generated. Do not infer relationships from class names alone.

## Isolation and lifecycle

Tenant context filters, company access policy and privacy/retention modules are present. Effective cross-company boundaries, deletion/retention behavior, backups, restore, and live transaction semantics have not been verified.

See [data and migration audit](../../audits/data-and-migrations.md).
