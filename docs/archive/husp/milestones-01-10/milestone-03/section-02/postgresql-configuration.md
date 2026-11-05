# MODULE 03: POSTGRESQL DATABASE CONFIGURATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 03 — Search Infrastructure and Environment Configuration  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Database Role in Search Architecture

PostgreSQL serves as the **relational search projection store** and transaction boundary for HUSP:
1. **Search Projections**: Maintains denormalized materialized projection tables:
   - `job_search_projection`
   - `candidate_search_projection`
   - `company_search_projection`
2. **Inbox / Outbox Propagation**: Maintains `search_inbox_event` and `search_outbox_event` tables for idempotent event tracking and reliable change capture.
3. **Audit & Query Logs**: Stores `recent_search_history` for personalized query suggestions and user history tracking.

---

## 2. Port Isolation & Anti-Collision Policy

```
[Developer Host Machine]
   └── Host Port 5432  <--- STRICTLY PROTECTED (Zero HirrApp container bindings)

[Docker Desktop / Compose Engine]
   └── Container "hyrrapp-services-postgres"
         ├── Internal Port: 5432
         └── Host Published Port: 127.0.0.1:5433:5432
```

- **Architectural Guarantee**: Under no circumstances may any Docker Compose file or development script bind PostgreSQL to host port `5432`.
- **Automated Verification**: `SearchServiceArchitectureTest.java` walks the entire service codebase and enforces that no references to port `5432` exist in configuration or source code.
- **Microservices Compose Configuration**:
  ```yaml
  postgres-services:
    image: postgres:16-alpine
    container_name: hyrrapp-services-postgres
    networks:
      - hyrrapp-ms-net
    environment:
      POSTGRES_DB: hyrrapp_services
      POSTGRES_USER: postgres
      POSTGRES_PASSWORD: ${DB_PASSWORD:-hyrrapp_dev_password}
    ports:
      - "127.0.0.1:5433:5432"
    volumes:
      - hyrrapp_services_pgdata:/var/lib/postgresql/data
  ```

---

## 3. Connection Pooling & HikariCP Configuration

The Search Service connects to PostgreSQL via HikariCP with the following production recommendations:
- `maximum-pool-size`: 10 connections per service instance.
- `minimum-idle`: 2 connections.
- `connection-timeout`: 30,000 ms.
- `idle-timeout`: 600,000 ms (10 minutes).
- `max-lifetime`: 1,800,000 ms (30 minutes).
- `leak-detection-threshold`: 15,000 ms.

---

## 4. Schema Initialization (`schema.sql`)

The Search Service provides DDL in `src/main/resources/schema.sql` defining:
1. `job_search_projection` with indexes on `status`, `company_id`, `work_mode`, `employment_type`.
2. `candidate_search_projection` with indexes on `visibility`, `status`.
3. `company_search_projection` with indexes on `verified`, `industry`.
4. `recent_search_history` with index on `(user_id, timestamp)`.
5. `search_inbox_event` with unique index on `event_id` ensuring idempotency.

