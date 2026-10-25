# Module 17 — Per-Service Database & Migration Strategy

## Database-per-Service Architecture, Isolation Strategy, Schema Governance & Migration Planning

**Platform:** HirrApp Enterprise Talent Platform  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Module:** 17 of 50  
**Status:** Complete & Certified (**PASS**)  

---

## 1. Executive Summary

Module 17 establishes the foundational data architecture for HirrApp's transition from a monolithic PostgreSQL shared database (`hyrrapp_services` / `HyrrApp`) to an independently governed, production-grade **Database-per-Service** architecture.

Building upon Module 15 (Cross-Domain Coupling Inventory) and Module 16 (Scalar IDs & Domain Reference Refactor), this module establishes:
1. **Target Database Isolation Model:** Evaluated Separate Instances (Option A), Separate Logical Databases (Option B), and Separate Schemas (Option C). Selected **Separate Logical Databases (Option B)** as the target architecture, with a **Dedicated Multi-Schema Transition Plan (Option C)** for local development and non-prod environments.
2. **Service-Specific Datasource Configuration:** Refactored extracted microservices (`hyrrapp-notification-service`, `hyrrapp-billing-service`) to support dedicated service-prefixed environment variables (`HIRR_NOTIFICATION_DB_URL`, `HIRR_BILLING_DB_URL`), bounded HikariCP connection pools (max 10, idle 2, max lifetime 30m), and isolated database identities.
3. **Single-Writer Authority & Write Boundaries:** Formalized authoritative data ownership across all 10 canonical domains via `DatabaseOwnershipRegistry`. Prohibited all cross-service writes, shared entity mutations, and distributed transactions.
4. **Migration Tooling & Schema Governance:** Standardized versioned, non-destructive Flyway migration governance (`V{major}_{minor}__{description}.sql`) across 67 manual migration scripts with 100% version uniqueness and zero destructive statements (`DROP TABLE`/`DROP COLUMN`/`TRUNCATE`).
5. **Dynamic Job Form Data Safety:** Strictly preserved the versioned Dynamic Job Form Engine. Maintained immutable published form versions (`JobFormVersion.versionNumber`) and historical application answer snapshots (`JobApplication.formAnswersJson` linked to `formVersionId`).
6. **Developer Safety & Host Port 5432 Protection:** Enforced zero-trust port 5432 protection via fail-closed static and test checks. All automated tests run against isolated in-memory H2 or ephemeral Testcontainers.

---

## 2. Target Database Topology

```mermaid
flowchart TD
    subgraph Ingress [Edge API Gateway :8080]
        GW[hyrrapp-gateway]
    end

    subgraph Microservices [Independently Deployable Microservices]
        NOTIF[hyrrapp-notification-service :8082]
        BILL[hyrrapp-billing-service :8083]
        CORE[hyrrapp-core-backend / Monolith :8081]
    end

    subgraph Persistence [PostgreSQL Database-per-Service Topology]
        DB_NOTIF[(Database: hyrrapp_notification<br/>Owner: hyrrapp_notif_user<br/>Tables: notification_events, webhook_deliveries)]
        DB_BILL[(Database: hyrrapp_billing<br/>Owner: hyrrapp_bill_user<br/>Tables: billing_plans, subscriptions, invoices, payments)]
        DB_CORE[(Database: hyrrapp_services<br/>Schemas: iam, company, jobs, candidate, application, interview, recommendation, governance, analytics)]
    end

    GW -->|/api/notifications/**| NOTIF
    GW -->|/api/billing/**| BILL
    GW -->|/api/**| CORE

    NOTIF -->|HIRR_NOTIFICATION_DB_URL| DB_NOTIF
    BILL -->|HIRR_BILLING_DB_URL| DB_BILL
    CORE -->|SPRING_DATASOURCE_URL| DB_CORE
```
