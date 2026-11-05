# HUSP Module 53 — Deployment and Rollback Compatibility

## 1. Staged Deployment Coexistence

During rolling deployments or blue/green releases (Module 50), application instances running version $N$ and version $N+1$ will coexist in production and process concurrent traffic from the same database and Kafka topics.

```
       [ Client Traffic / Load Balancer ]
                    |
          +---------+---------+
          |                   |
          v                   v
     [ Pods (v1.0) ]     [ Pods (v1.1) ]
          |                   |
          +---------+---------+
                    |
                    v
    [ Shared PostgreSQL & Kafka Topics ]
```

---

## 2. Coexistence Rules & Invariants

1. **Dual-Version Event Reading**:
   When Pod $N+1$ begins publishing event schema version 2, Pod $N$ must continue consuming those events without crashing. Because Jackson is configured with `FAIL_ON_UNKNOWN_PROPERTIES = false`, Pod $N$ safely ignores the new fields and processes the core envelope.
2. **Rollback Safety**:
   If version $N+1$ contains an unexpected runtime defect and operations triggers an emergency rollback to version $N$:
   - Events published by version $N+1$ into Kafka during the deployment window remain readable by version $N$.
   - No data corruption occurs.
   - Idempotency records in `SearchInboxEvent` remain valid.
3. **Frontend Coexistence**:
   Users with active browser sessions running older cached JavaScript bundles continue to send requests without `apiVersion`. The backend defaults safely to `v1`, preventing broken user experiences.

