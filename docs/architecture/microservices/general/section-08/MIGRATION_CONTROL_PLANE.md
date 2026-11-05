# Module 04 — Migration Control Plane & Governance Architecture
## Architectural Specification for Reversible, Observable, and Controlled Microservices Migration

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** MIGRATION-CONTROL-PLANE-04  
**Module:** 04 of 50 — Migration Control Plane & Rollback Strategy  
**Phase:** Phase A — Architecture, Planning & Migration Safety  
**Status:** Architecture Approved  
**Last Updated:** 2026-10-24  

---

## 1. Executive Summary & Control Plane Purpose

Migrating an active talent platform from a modular monolith to 13 autonomous microservices under the **Strangler Fig pattern** carries immense operational risk. Without an explicit, centralized migration control plane, service extractions risk uncoordinated database writes, routing loops, untracked schema divergence, and irreversible data loss.

The **HirrApp Migration Control Plane** provides:
1. **Zero-Downtime Traffic Routing:** Dynamically shifts traffic from the monolithic kernel to extracted microservices via [GatewayRouteRegistry](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/gateway/GatewayRouteRegistry.java) and [GatewayForwardingService](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/gateway/GatewayForwardingService.java).
2. **Deterministic Canary Governance:** Uses [DeterministicRolloutBucketService](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/featureflag/service/DeterministicRolloutBucketService.java) to achieve hash-stable cohort rollouts (0.01% resolution).
3. **Single-Writer Enforcement:** Guarantees that at every step of migration, exactly one service authoritatively owns each business aggregate.
4. **Automated Rollback Triggers:** Instantly reverts traffic upon threshold breaches (error rate > 1%, P99 latency > 1200ms, or data reconciliation mismatch).
5. **Database Protection:** Strictly preserves host PostgreSQL (port 5432) as an untouched baseline, conducting all migration validations in isolated test databases (port 5433).

---

## 2. Control Plane Architecture & Anti-Circular Invariant

```mermaid
flowchart TD
    subgraph Client & Edge Layer
        User[Web Browser / Mobile Client] -->|HTTPS| GW[hyrrapp-gateway]
    end

    subgraph Independent Migration Control Plane
        Config[External Configuration / Consul / GitOps]
        FF[DeterministicRolloutBucketService<br/>Feature Flag & Canary Engine]
        RouteReg[GatewayRouteRegistry & Dynamic Dispatcher]
        Audit[FeatureAuditService & Governance Log]
    end

    subgraph Dual Target Runtime
        Mono[HirrApp Monolith Kernel<br/>Port 8081]
        Micro[Extracted Microservice<br/>Port 8082+]
    end

    subgraph Isolated Persistence Layer
        DB_Mono[(Monolith DB<br/>Port 5432 - PROTECTED)]
        DB_Micro[(Microservice DB<br/>Port 5433 - ISOLATED)]
        Kafka[(Apache Kafka Cluster)]
    end

    GW --> RouteReg
    RouteReg --> FF
    FF -->|Default / Legacy| Mono
    FF -->|Canary / Cutover| Micro

    Mono --- DB_Mono
    Micro --- DB_Micro
    Micro -.->|Outbox Stream| Kafka
    Kafka -.->|Reconciliation Consumer| Mono
```

### 2.1 The Anti-Circular Independence Invariant
> **Architectural Rule:**
> The Migration Control Plane must NOT depend on any business domain service that is actively undergoing migration.

If the control plane were embedded inside `hyrrapp-governance-service` or `hyrrapp-identity-service`, a failure during the migration of those services would render the control plane inoperable, preventing automated rollback. 

Therefore, migration controls reside within:
1. **Edge Gateway Configuration:** Externalized route definitions and dynamic routing flags evaluated in memory within `hyrrapp-gateway`.
2. **Deterministic Hash Functions:** In-process SHA-256 evaluation ([DeterministicRolloutBucketService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/featureflag/service/DeterministicRolloutBucketService.java)) requiring zero cross-network database calls.
3. **Redis Edge Routing Cache:** Ephemeral route states with fallback to safe monolithic defaults if Redis is partitioned.

---

## 3. The 16-State Migration State Machine

Every individual service extraction (e.g. Identity, Jobs, Billing) must advance through a formal, evidence-gated 16-state lifecycle. Progression is strictly gated by automated checks and human authorization:

```mermaid
stateDiagram-v2
    [*] --> DISCOVERED
    DISCOVERED --> DESIGNED: Architecture & Contracts Approved
    DESIGNED --> IMPLEMENTING: Maven Reactor & DB Schema Initialized
    IMPLEMENTING --> TESTING: Code Complete
    TESTING --> READY_FOR_SHADOW: Unit & CDC Tests Pass (100%)
    TESTING --> BLOCKED: Tests Fail / Coupling Found
    
    READY_FOR_SHADOW --> SHADOWING: Shadow Routing Enabled
    SHADOWING --> READY_FOR_CANARY: Zero Side-Effect Divergence (48h)
    SHADOWING --> ROLLBACK_REQUIRED: Shadow Mismatch Detected
    
    READY_FOR_CANARY --> CANARY: Canary 1% -> 5% -> 25%
    CANARY --> READY_FOR_CUTOVER: SLOs & Reconciliation Pass (72h)
    CANARY --> ROLLBACK_REQUIRED: Error Rate > 1% / SLO Breach
    
    READY_FOR_CUTOVER --> CUTOVER: 100% Traffic Shifted to Microservice
    CUTOVER --> VERIFYING: Single-Writer Ownership Transferred
    VERIFYING --> STABILIZED: 7 Days Stable Operation
    VERIFYING --> ROLLBACK_REQUIRED: Critical Defect / Data Divergence
    
    ROLLBACK_REQUIRED --> ROLLED_BACK: Emergency Route Reversion Executed
    ROLLED_BACK --> DESIGNED: Post-Mortem & Re-planning
    
    STABILIZED --> COMPLETED: Monolith Code & Legacy Tables Retired
    COMPLETED --> [*]
    BLOCKED --> DESIGNED: Dependency Remediated
```

---

## 4. State Transition Matrix & Gate Requirements

| From State | To State | Mandatory Entry Evidence & Gate Criteria | Authorized Role | Reversion Action on Failure |
|---|---|---|---|---|
| `DISCOVERED` | `DESIGNED` | Approved Domain Boundaries (`MODULE_02`), Data Ownership Matrix, and OpenAPI/Event Contracts (`MODULE_03`). | Principal Architect | Return to `DISCOVERED` |
| `DESIGNED` | `IMPLEMENTING`| Maven service skeleton compiled; isolated Flyway migrations initialized; zero cross-domain JPA references. | Lead Software Engineer | Pause implementation |
| `IMPLEMENTING`| `TESTING` | Service compiles; unit test coverage $\ge 80\%$; WireMock contract stubs green; Transactional Outbox verified. | QA Automation Lead | Return to `IMPLEMENTING` |
| `TESTING` | `READY_FOR_SHADOW` | All unit, contract, and database governance tests pass; zero unapproved Flyway migrations. | Architecture Review Board (ARB) | Transition to `BLOCKED` |
| `READY_FOR_SHADOW` | `SHADOWING` | Gateway shadow filter configured; read-only requests cloned asynchronously; side-effects strictly disabled. | SRE On-Call Lead | Disable shadow filter |
| `SHADOWING` | `READY_FOR_CANARY` | 48 hours of shadow traffic; response body diff $< 0.05\%$; P99 latency within 10% of monolith baseline. | Principal Architect & SRE | Terminate shadow routing |
| `READY_FOR_CANARY` | `CANARY` | Feature flag `migration.canary.{service}` active; deterministic bucketing (1% -> 5% -> 25%); reconciliation job running. | Release Manager | Instant revert to 0% canary |
| `CANARY` | `READY_FOR_CUTOVER` | 72 hours canary at 25%; zero reconciliation errors; error rate $< 0.1\%$; P99 latency $< 800\text{ms}$. | ARB & Product Owner | Revert canary to 0% |
| `READY_FOR_CUTOVER`| `CUTOVER` | Data backfill complete; write ownership transferred to microservice; 100% traffic routed via gateway. | VP Engineering & Principal Architect | Trigger `ROLLBACK_AND_RECOVERY_RUNBOOK` |
| `CUTOVER` | `VERIFYING` | Full production traffic handled by microservice; monolith in read-only reverse sync mode. | SRE On-Call Lead | Execute emergency rollback |
| `VERIFYING` | `STABILIZED` | 7 consecutive days of 100% traffic; zero data divergence; error budget intact; SLOs met. | Production Operations Lead | Fix forward or roll back |
| `STABILIZED` | `COMPLETED` | Monolith dead code, unused controllers, and deprecated tables dropped; documentation certified. | Principal Architect | N/A |
| Any State | `ROLLBACK_REQUIRED` | Automatic trigger on error spike ($> 1\%$), data mismatch, or security regression. | Automated Alert / SRE | Transition to `ROLLED_BACK` |

---

## 5. Control Plane Roles & Governance Responsibilities

To ensure clear accountability, operations within the migration control plane are restricted by Role-Based Access Control (RBAC):

1. **Architecture Review Board (ARB):** Authorizes state transitions from `DESIGNED` to `IMPLEMENTING`, and `READY_FOR_CUTOVER` to `CUTOVER`.
2. **Site Reliability Engineer (SRE On-Call):** Holds primary authority over Canary percentage increases (1% -> 5% -> 25%) and immediate execution of emergency rollbacks.
3. **Domain Engineering Lead:** Authorizes data backfills, verifies schema reconciliation, and signs off on business functional equivalence.
4. **Automated Canary Engine:** Executes health-check queries every 60 seconds; automatically sets canary percentage to 0% if circuit breaker trip rate exceeds 5%.

---

## 6. Audit & Traceability Invariants

Every state transition, canary adjustment, and routing modification must be durably recorded:
- **Audit Storage:** All routing mutations are appended to the `migration_audit_log` table and emitted as a `governance.audit.recorded` event on Kafka.
- **Trace Propagation:** Every proxied HTTP request must carry `X-Correlation-Id`, `X-Auth-User-Id`, and a routing tag (`X-HirrApp-Route-Target: monolith | microservice`) for end-to-end distributed tracing analysis.
