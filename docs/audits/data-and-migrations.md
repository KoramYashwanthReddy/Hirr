# Data and migration audit

## Evidence

- Main runtime config is `src/main/resources/application.yaml`; PostgreSQL JDBC is configured with environment-variable fallbacks.
- Schema bootstrap points at `classpath:db/schema.sql` and uses `^^^` as the SQL initialization separator.
- The baseline file contains 480 `CREATE TABLE` statements and 468 unique table names by simple static text extraction. This is not a live database table count.
- `src/main/resources/db/manual/` contains 367 `.sql` files. File names use manual V-style labels; their execution is not configured in the root POM through Flyway or Liquibase.
- Root POM has Spring Data JPA and PostgreSQL dependencies.
- There are 779 Java files named `*Entity.java` under module packages; the count includes nested domain areas and does not equal database tables.

## Unknowns

No database was started or queried. Actual deployed schema, migration order, applied versions, constraints, indexes, foreign keys, data retention, backup/restore, transaction boundaries, and drift between entity mappings and SQL remain unverified. Manual SQL content should be reconciled against schema bootstrap and environment-specific DDL before release.
