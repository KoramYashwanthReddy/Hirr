# MODULE 04: POSTGRESQL DEVELOPMENT ENVIRONMENT VALIDATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 04 — Search Development Environment and Dependency Validation  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. PostgreSQL Environment Audit & Discovery

### Empirical Verification:
Executing `Get-NetTCPConnection` revealed:
```text
LocalAddress LocalPort  State   OwningProcess  Process Name
------------ ---------  -----   -------------  ------------
0.0.0.0           5432  Listen  8088           postgres.exe
```
The developer host environment possesses a running native PostgreSQL instance on standard port `5432`.

### Architectural Guarantee Validated:
- **Zero Port 5432 Ingress in HUSP**: In `docker-compose.microservices.yml`, PostgreSQL is strictly exposed on `127.0.0.1:5433:5432`.
- **Zero Collision Risk**: The HUSP container mapping (`5433`) completely prevents interference with the host's existing database on `5432`.
- **Architectural Test Verification**: `SearchServiceArchitectureTest.java` walks all search service files to ensure no references to port `5432` exist in configuration or code.

---

## 2. Test-Database Isolation

For all local testing and CI workflows:
- **Test Database**: Fast in-memory H2 database running with PostgreSQL compatibility mode:
  ```yaml
  spring:
    datasource:
      url: jdbc:h2:mem:search_test_db;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE
      driver-class-name: org.h2.Driver
      username: sa
      password: ""
  ```
- **Schema Initialization**: `src/main/resources/schema.sql` automatically runs on test startup, creating:
  - `job_search_projection`
  - `candidate_search_projection`
  - `company_search_projection`
  - `recent_search_history`
  - `search_inbox_event`
- **Isolation Guarantee**: Tests never attempt to connect to production or developer host PostgreSQL instances.

---

## 3. Production & Compose Configuration

When running via Docker Compose:
- **Container**: `postgres-services` (`postgres:16-alpine`)
- **Internal Network URL**: `jdbc:postgresql://postgres-services:5432/hyrrapp_services`
- **Host Published URL**: `jdbc:postgresql://127.0.0.1:5433/hyrrapp_services`
- **Database Password**: Externalized via `${DB_PASSWORD:-hyrrapp_dev_password}`.
- **Healthcheck**: Evaluated via `pg_isready -U postgres -d hyrrapp_services`.

