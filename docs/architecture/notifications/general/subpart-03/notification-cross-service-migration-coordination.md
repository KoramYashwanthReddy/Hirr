# Notification Cross-Service Migration Coordination

## 1. Service Ownership Boundaries

The `hyrrapp-notification-service` is the sole authoritative owner of all notification database schemas, tables, and migrations:

```
[Applications Service]    [Billing Service]    [Interview Service]    [Identity Service]
         \                      |                    /                     /
          \                     |                   /                     /
           \                    v                  /                     /
     [REST APIs]      [Domain Events / Kafka] [Internal Auth Context]   /
             \                  |                  /                   /
              \                 v                 /                   /
             +-------------------------------------------------------+
             |         hyrrapp-notification-service                 |
             |  - Sole owner of notification database tables         |
             |  - Manages its own Flyway migration pipeline           |
             |  - Exposes published contracts & events               |
             +-------------------------------------------------------+
                                        |
                                        v
                       [Service-Owned PostgreSQL Database]
```

### Prohibited Cross-Service Anti-Patterns:
1. **Shared Database Direct Writes:** Other microservices (Billing, Interview, Identity) must never execute direct SQL queries, joins, or migrations against notification-owned tables.
2. **Cross-Service Foreign Keys:** Relational foreign keys between notification tables and tables in other service databases (e.g., `companies`, `users`) are forbidden at the database engine level; logical identifiers (`userId`, `tenantId`, `jobId`) are validated through service APIs and JWT contexts.

---

## 2. Coordinated Deployment Sequencing

When a feature requires coordinated changes across multiple services (e.g., Billing introducing a new subscription tier entitlement while Notification Service introduces a new notification channel):

1. **Step 1 (Schema Expand):** Notification Service applies backward-compatible schema expansion (`V_next`).
2. **Step 2 (Notification Deploy):** Notification Service deploys code capable of handling both old and new payload structures, gated by Module 43 feature flags.
3. **Step 3 (Consumer Deploy):** Upstream producer services (e.g., Billing Service) deploy updated event publishers adhering to published contracts (Module 41).
4. **Step 4 (Progressive Activation):** Feature flag is progressively enabled for canary tenants.
5. **Step 5 (Deferred Cleanup):** Deprecated columns and fallback routes are retired in a subsequent release cycle.

---

## 3. Rollout Deployment Gates

Before any production database migration is approved:
* `GATE 1`: Migration scripts tested against a representative staging clone of the schema.
* `GATE 2`: Zero-downtime expand-and-contract compliance verified (no destructive operations).
* `GATE 3`: Data integrity verification suite passes with zero orphaned records.
* `GATE 4`: Rollback and forward-recovery runbook documented and signed off.

