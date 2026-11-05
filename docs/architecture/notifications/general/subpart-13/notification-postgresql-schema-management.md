# Notification & Email PostgreSQL Schema Management & Migration Governance

**Document Reference:** `HIRR-NOTIF-MOD-04-SCHEMA-MGMT`  
**Module Identifier:** `Module 04` (Fixed 50-Module Roadmap)  
**Target Ecosystem:** Versioned Flyway Migrations, Hibernate DDL Policy & Zero-Downtime Schema Evolution  
**Author:** Principal Database Architect & Migration Engineer  
**Date:** October 31, 2026  
**Status:** APPROVED FOR MODULE 04  

---

## 1. PostgreSQL Schema Isolation Strategy

HirrApp adopts a **Dedicated Logical PostgreSQL Database Strategy** (`notification_db`) hosted on the enterprise PostgreSQL cluster:
- **Logical Independence:** Complete namespace separation. The notification service connects using dedicated credentials that possess permissions exclusively over `notification_db`.
- **Physical Co-location:** While residing on the primary PostgreSQL port `5432` cluster in staging/production, logical database separation guarantees that cross-database table joins are physically impossible in PostgreSQL.
- **Port 5432 Invariant:** The default PostgreSQL port `5432` is strictly preserved. Zero port remapping or destructive cluster teardown is permitted.

---

## 2. Versioned Flyway Migration Architecture

All DDL modifications in `hyrrapp-notification-service` are managed through versioned Flyway migrations located at:
`services/hyrrapp-notification-service/src/main/resources/db/migration/`

```
db/migration/
  ├── V1__notification_service_baseline_schema.sql
  ├── V2__notification_data_integrity_and_retention_indexes.sql
  ├── V3__module17_notification_policy_engine.sql
  ├── V4__module19_email_template_studio.sql
  ├── V5__module21_email_delivery_provider_and_dns.sql
  ├── V6__module22_suppression_and_delivery_events.sql
  ├── V7__module23_inbox_preferences_quiet_hours_digest.sql
  ├── V8__module24_background_jobs_and_scheduling.sql
  └── V9__module25_realtime_sse_and_push_subscriptions.sql
```

### 2.1 Migration Naming & Versioning Rules
1. **Immutable History:** Never modify an applied migration file. Any subsequent schema evolution must append a new sequentially numbered version (e.g. `V10__...`).
2. **Naming Convention:** `V{Version}__{module_and_feature_description}.sql` (double underscore delimiter).
3. **Idempotent DDL:** Every DDL statement must employ idempotent clauses (`CREATE TABLE IF NOT EXISTS`, `CREATE INDEX IF NOT EXISTS`, `ADD COLUMN IF NOT EXISTS`).

---

## 3. Hibernate Schema Management Policy (`ddl-auto`)

Uncontrolled Hibernate schema generation (`update` or `create-drop`) is strictly prohibited in production.

### 3.1 Environment-Specific Configuration

| Environment | Spring Active Profile | `spring.jpa.hibernate.ddl-auto` | `spring.sql.init.mode` | Migration Mechanism |
| :--- | :---: | :---: | :---: | :--- |
| **Local Unit / Test** | `test` / `default` | `update` / `none` | `always` (`schema.sql`) | H2 In-Memory (PostgreSQL Mode) |
| **Staging** | `stage` | `validate` | `never` | Versioned Flyway Migrations |
| **Production** | `prod` | **`validate`** | **`never`** | Versioned Flyway Migrations |

### 3.2 Production Verification (`application-prod.yaml`)
```yaml
spring:
  config:
    activate:
      on-profile: prod
  datasource:
    driver-class-name: org.postgresql.Driver
  jpa:
    hibernate:
      ddl-auto: validate # Strictly validates entities against Flyway schema on startup
    show-sql: false
  sql:
    init:
      mode: never # Prevents raw initialization scripts from executing
```
*Benefit:* If an entity is updated without an accompanying Flyway migration, the application fails fast on startup rather than attempting dangerous in-place schema alterations.

---

## 4. Expand-and-Contract Migration Pattern

To ensure zero-downtime deployments without locking tables:
1. **Expand Phase:** Add new nullable columns or tables via Flyway migration. Deploy new microservice version capable of reading/writing both old and new formats.
2. **Backfill Phase:** Run an asynchronous background script chunking data updates into batches of 5,000 rows.
3. **Contract Phase:** Once 100% of traffic utilizes the new structure, a subsequent migration adds `NOT NULL` constraints and drops deprecated columns.
