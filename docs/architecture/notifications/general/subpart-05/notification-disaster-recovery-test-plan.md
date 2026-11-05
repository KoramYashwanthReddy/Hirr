# HirrApp Notification Service — Disaster Recovery Test Plan & Game Day Protocol

## 1. Objectives & Testing Principles
The purpose of the Disaster Recovery Test Plan is to validate the resilience, recovery velocity, and automated failover controls of the **HirrApp Notification & Delivery Microservice** under simulated catastrophic failures.

### Key Principles
- **Production Grounding**: Recovery tests must simulate realistic failure states including sudden primary network partitions, PostgreSQL ungraceful termination, Redis cluster node drops, and webhook latency spikes.
- **Data Protection Guardrails**: DR simulations must never execute destructive wipes (`DROP`, `TRUNCATE`, `FLUSHALL`) against persistent datastores.
- **Repeatable Verification**: Chaos and failover drills must be scriptable and verifiable via automated assertions.

## 2. Test Matrix & Disaster Scenarios

| Scenario ID | Disaster Scenario | Injection Method | Expected Behavior | Pass Criteria |
| :--- | :--- | :--- | :--- | :--- |
| **DR-01** | Primary Region Outage (`us-east-1` total loss) | Simulate network blackhole to `us-east-1` API gateway | Preflight checks validate `us-west-2` health; failover orchestrator executes promotion | Standby promoted in < 15 min; RTO < 15 min, RPO < 60s; 0 uncommitted writes |
| **DR-02** | Primary PostgreSQL Unresponsive | Kill primary DB container process | In-flight dispatches paused; standby replica promoted via `pg_ctl promote` | Service reconnects to promoted replica; zero corrupt rows |
| **DR-03** | Network Split-Brain Partition | Isolate cross-region replication link | Regional resilience coordinator enforces writer fencing on primary before standby promotion | Zero dual-writer occurrence; 100% mutual exclusion |
| **DR-04** | Redis Cache Node Eviction | Terminate Redis master instance | Service falls back to database read-through; safe cache reconstruction without FLUSHALL | Zero cache corruption; rate limits degrade safely without 500 errors |
| **DR-05** | Dry-Run Failover Verification | Execute failover with `dryRun=true` | Validates replication lag, secrets parity, database readiness; applies 0 mutations | Role remains PRIMARY; zero state alterations |
| **DR-06** | Controlled Regional Failback | Re-establish replication and execute failback | Primary region catches up with standby WAL; writer authority restored safely | Role returns to PRIMARY; recovery mode restored to NORMAL |

## 3. Game Day Execution Protocol
1. **T-24h (Briefing)**: Announce drill window, verify backups are fresh, and validate operator JWT credentials.
2. **T-0 (Initiation)**: Freeze non-emergency deployments and trigger dry-run simulation endpoint.
3. **T+5m (Partition Injection)**: Fence primary region writer authority.
4. **T+10m (Promotion)**: Trigger target region promotion and verify database read/write readiness.
5. **T+15m (Reconciliation)**: Execute delivery reconciliation sweep and post-failover cache sanitization.
6. **T+30m (Verification & Sign-off)**: Run synthetic notification delivery suite to confirm candidate and employer alerts deliver cleanly.

