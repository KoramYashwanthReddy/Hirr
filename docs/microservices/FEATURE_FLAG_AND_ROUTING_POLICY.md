# Feature Flag & Traffic Routing Policy
## Governance for Migration-Routing Flags, Canary Cohorts, and Gateway Traffic Switching

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** FEATURE-FLAG-ROUTING-04  
**Module:** 04 of 50 — Migration Control Plane & Rollback Strategy  
**Phase:** Phase A — Architecture, Planning & Migration Safety  
**Status:** Architecture Approved  

---

## 1. Feature Flag Governance & Taxonomy

HirrApp enforces strict segregation of feature flags into four distinct operational tiers:

| Tier | Category Name | Prefix Convention | Primary Purpose | Change Authority | Maximum Lifetime |
|---|---|---|---|---|---|
| **Tier 1** | **Migration-Routing Flags** | `migration.route.*` | Controls whether traffic routes to monolith vs extracted microservice. | Principal Architect & Release Manager | Deleted $\le 30$ days after `STABILIZED` |
| **Tier 2** | **Emergency Kill Switches** | `killswitch.*` | Instantly disables a failing feature or circuit breaker to restore stability. | SRE On-Call Lead & Incident Commander | Permanent infrastructure |
| **Tier 3** | **Canary Rollout Flags** | `canary.rollout.*` | Governs cohort percentage and company-level targeting. | Release Manager | Deleted upon 100% cutover |
| **Tier 4** | **Business Feature Flags** | `feature.biz.*` | Product-level user features (e.g. AI resume screening, dark mode). | Product Management | Managed by Product lifecycle |

---

## 2. Deterministic Canary Rollout Engine

HirrApp leverages the existing [DeterministicRolloutBucketService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/featureflag/service/DeterministicRolloutBucketService.java) to achieve stable, deterministic user assignment across gateway nodes:

```mermaid
flowchart LR
    Req[Incoming HTTP Request] --> Key[Extract Subject Identifier<br/>X-Auth-User-Id OR Client IP]
    Key --> Hash[SHA-256 Hash Digest<br/>Salt: migration.canary.jobs]
    Hash --> Mod[Modulo 10,000 Buckets<br/>Resolution: 0.01%]
    Mod --> Eval{Bucket < RolloutThreshold?}
    Eval -->|Yes| Micro[Route to hyrrapp-job-service]
    Eval -->|No| Mono[Route to Monolith Kernel]
```

### 2.1 The Deterministic Invariant
> **Consistency Rule:**
> A user assigned to a microservice canary must REMAIN on that microservice throughout their active session. 

By hashing `salt + subjectId` modulo 10,000, user bucketing is mathematically invariant across all gateway instances without requiring cross-node distributed state.

---

## 3. Staged Traffic Routing Patterns

Traffic transitions for each domain must execute through the following five phases:

### Phase 1: Shadow Traffic (Read-Only)
- **Mechanism:** Gateway clones incoming read requests (`GET /api/jobs/*`) asynchronously. The primary request is fulfilled by the monolith; the cloned request is dispatched to the microservice in the background.
- **Side-Effect Prohibition:** Write operations (`POST`, `PUT`, `DELETE`) are **strictly prohibited** from shadow routing to prevent duplicate database mutations, accidental email dispatches, or duplicate billing charges.
- **Comparison:** Telemetry compares response status codes, payload structures, and execution latencies between monolith and shadow microservice.

### Phase 2: Internal Employee & Test Tenant Cohort
- **Mechanism:** Uses [CompanyOverrideService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/featureflag/service/CompanyOverrideService.java) to route internal test companies (e.g. `companyId = 1` - "HirrApp Internal Talent") to the microservice while 100% of production customers remain on the monolith.

### Phase 3: Gradual Canary Rollout (1% -> 5% -> 25%)
- **Mechanism:** Incremental expansion of the deterministic bucket threshold:
  1. **1% Canary:** Evaluate for 24 hours (smoke tests, memory stability).
  2. **5% Canary:** Evaluate for 24 hours (connection pools, database I/O).
  3. **25% Canary:** Evaluate for 48 hours (reconciliation stability, outbox event latency).

### Phase 4: Full Cutover (100% Traffic)
- **Mechanism:** Update gateway route definition in [GatewayRouteRegistry](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/gateway/GatewayRouteRegistry.java) setting `target = "hyrrapp-{service}"`. The microservice assumes 100% authoritative ownership.

### Phase 5: Legacy Decommissioning & Flag Cleanup
- **Mechanism:** After 7 consecutive days in `STABILIZED` state, the routing flag is retired, monolith dead code is removed, and the route mapping is permanently baked into the gateway configuration.

---

## 4. Flag Lifecycle Governance & Cleanup Mandate

1. **Mandatory Metadata:** Every migration flag must specify:
   - `flagKey`: Unique string identifier
   - `owner`: Named tech lead and team
   - `createdDate`: ISO-8601 date
   - `expirationDate`: Hard deletion deadline ($\le 60$ days from creation)
   - `fallbackDefault`: Default behavior if Redis/config is unreadable (always defaults to `MONOLITH`)
2. **Automated Flag Hygiene:** CI/CD scans the repository weekly. Any migration flag remaining active $\ge 60$ days generates a blocking P1 technical debt ticket.
