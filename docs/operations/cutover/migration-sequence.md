# MODULE 57: PRODUCTION MIGRATION SEQUENCE & DEPENDENCY GRAPH

**Document ID:** HIRR-M57-SEQUENCE-001  
**Project:** HirrApp Enterprise Recruitment Platform  
**Target Pattern:** Strangler Fig with Deterministic Canary Routing  
**Status:** PROPOSED — NOT YET AUTHORIZED FOR PRODUCTION  

---

## 1. Architecture Dependency Graph

The migration sequence must respect transactional dependencies, data ownership boundaries, and operational blast radiuses. Services cannot be cut over in arbitrary or module-number order.

```mermaid
flowchart TD
    subgraph Phase 0: Edge Ingress & Boundary
        GW["hyrrapp-gateway (Edge Ingress & Header Sanitization)"]
    end

    subgraph Phase 1: Decoupled Edge & Asynchronous Services
        NOTIF["hyrrapp-notification-service (Email/SMS/Push)"]
        SEARCH["hyrrapp-search-service (Elasticsearch Indexing)"]
    end

    subgraph Phase 2: Core Domain Entities & Read Models
        IDENT["hyrrapp-identity-service (Auth, JWT, Session)"]
        PROF["hyrrapp-profile-service (Candidates & Skills)"]
        COMP["hyrrapp-company-service (Company & Recruiters)"]
    end

    subgraph Phase 3: Complex Transacted Business Operations
        BILL["hyrrapp-billing-service (Stripe Webhooks & Entitlements)"]
        INTV["hyrrapp-interview-service (Calendar & Scheduling)"]
    end

    subgraph Phase 4: Core Monolith Kernel & Decommissioning
        MONO["Modular Monolith (careertrack-backend)"]
    end

    GW --> NOTIF
    GW --> SEARCH
    GW --> IDENT
    IDENT --> PROF
    IDENT --> COMP
    PROF --> INTV
    COMP --> BILL
    BILL --> MONO
    INTV --> MONO
```

---

## 2. Dependency-Aware Migration Phasing

### Phase 0: Edge Gateway & Security Sanitization
* **Target:** `hyrrapp-gateway`
* **Prerequisites:**
  - Route configurations verified against backend port bindings.
  - `GatewayHeaderSanitizationFilter` active to strip untrusted `X-User-Id` / `X-Tenant-Id`.
  - Rate-limiting Redis instance operational.
* **Cutover Strategy:** Deploy edge gateway in front of the modular monolith. Route 100% of external traffic through the gateway to the monolith backend.
* **Risk:** Ingress misconfiguration could block external ingress.
* **Rollback:** Direct DNS / load-balancer routing back to the monolith ingress point.

### Phase 1: Decoupled & Asynchronous Services (Low Blast Radius)
* **Target Services:** `hyrrapp-notification-service`, `hyrrapp-search-service`
* **Prerequisites:**
  - Kafka topics provisioned (`notification.dispatch.v1`, `job.indexed.v1`).
  - Monolith Transactional Outbox active and publishing domain events reliably.
  - Target stores (Notification DB, Elasticsearch) isolated and provisioned.
* **Cutover Strategy:**
  - *Notification:* Run in parallel (shadow mode), verify idempotency, then switch notification dispatch to the dedicated service.
  - *Search:* Dual indexing via Kafka events, verify search result parity, then route `/api/v1/search/*` through gateway.
* **Rollback:** Toggle gateway route back to `/api/v1/monolith-search/*` or revert notification topic subscription.

### Phase 2: Core Domain Read/Write Decoupling
* **Target Services:** `hyrrapp-identity-service`, `hyrrapp-profile-service`, `hyrrapp-company-service`
* **Prerequisites:**
  - Logical PostgreSQL schema separation (`identity_schema`, `profile_schema`, `company_schema`).
  - Cross-schema foreign keys converted to logical UUID references.
  - User and Profile data backfilled and verified via `CutoverGovernanceEngine.verifyDataReconciliation`.
* **Cutover Strategy:** Canary routing starting at 5% tenant traffic using deterministic hashing in `TrafficRoutingManager`, expanding to 25%, 50%, and 100% over a 7-day observation period.
* **Rollback:** Emergency abort (`TrafficRoutingManager.emergencyRollbackToMonolith`) to return all traffic to monolith within 30 seconds.

### Phase 3: Transacted & Financial Services (High Blast Radius)
* **Target Services:** `hyrrapp-billing-service`, `hyrrapp-interview-service`
* **Prerequisites:**
  - Payment idempotency keys verified for all Stripe webhooks.
  - Entitlement enforcement parity verified against Module 56 authorization rules.
  - Google Calendar OAuth refresh tokens and tenant credentials synchronized.
* **Cutover Strategy:** Strict Blue/Green deployment with zero dual-writes. Webhook endpoints switched via Stripe dashboard API during scheduled maintenance window.
* **Rollback:** Replay unprocessed Stripe events from dead-letter queue; revert webhook URL to monolith endpoint.

### Phase 4: Monolith Kernel Decommissioning
* **Target:** Deprecated modules in `careertrack-backend`
* **Prerequisites:**
  - 100% traffic shifted to standalone services for a minimum 30-day soak period.
  - Zero incoming calls recorded in centralized telemetry (`module-54`).
  - Monolith Decommissioning Register fully approved by Principal Architect and Release Manager.
* **Strategy:** Controlled deprecation, code pruning, and database foreign key cleanup.

---

## 3. Mandatory Release Gates by Phase

| Phase | Target Service | Mandatory Verifications Required | Approval Authority |
| :--- | :--- | :--- | :--- |
| **0** | Edge Gateway | Latency overhead < 5ms, TLS termination, Header sanitization | SRE Lead |
| **1** | Notification & Search | Event delivery SLA (p99 < 500ms), Elasticsearch sync parity | Observability & Data Lead |
| **2** | Identity & Profiles | Zero data mismatches via checksums, BCrypt verification, RBAC parity | Security Lead & Data Architect |
| **3** | Billing & Interviews | Financial reconciliation (100% Stripe parity), Zero double-billing | VP of Engineering & Product Lead |
| **4** | Monolith Retirement | 30-day soak period, Zero dependent background cron jobs | Change Advisory Board (CAB) |
