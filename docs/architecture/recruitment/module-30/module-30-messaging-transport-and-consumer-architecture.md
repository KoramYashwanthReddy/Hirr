# Module 30 — Messaging Transport & Consumer Architecture

## 1. System Topology & Dual-Mode Transport

HirrApp is deployed as an enterprise recruitment platform designed for high throughput, sub-second latency, and fault-tolerant distributed operation. The messaging architecture supports a dual-mode transport pattern:
1. **Asynchronous Distributed Transport (Kafka)**: Inter-service events are published to partitioned Kafka topics and ingested by worker nodes using `ReliableKafkaConsumerAdapter`.
2. **In-Process Modular Event Bus (Spring Application Events)**: When operating in single-node or test environments, `DomainEvent` instances published within Spring are ingested synchronously or asynchronously via `RecruitmentEventDispatcher`.

Both transport paths funnel into the identical **Recruitment Consumer Coordinator**, ensuring that idempotency, security, ordering, and transaction boundaries are universally applied regardless of network origin.

---

## 2. Core Architectural Components

### 2.1 RecruitmentEventDispatcher
The central ingestion gateway. It intercepts domain events from Kafka consumers or in-process listeners, maps them into canonical `EventEnvelope<Map<String, Object>>` envelopes, and locates all registered `RecruitmentEventConsumer` implementations that support the given `EventType`.

### 2.2 RecruitmentConsumerCoordinator
The enterprise orchestrator. Responsible for:
- MDC distributed tracing context propagation (`traceId`, `correlationId`, `tenantId`, `eventId`).
- Multi-tenant boundary verification.
- Aggregate monotonic version validation via `AggregateOrderingGuard`.
- Deduplication and claim management via `ConsumerInboxService`.
- Atomic transaction execution uniting domain mutations and inbox status commits.
- Failure classification and routing to `RETRY_PENDING` or `QUARANTINED`.

### 2.3 Concrete Recruitment Consumers
- **`RecruitmentApplicationLifecycleProjectionConsumer`**: Projects recruitment decisions, offer acceptances, and final hiring confirmations onto `JobApplication` status.
- **`RecruitmentOnboardingPrerequisiteConsumer`**: Intercepts `JOB_OFFER_ACCEPTED` to stage `PreHireWorkflow` onboarding prerequisite packages.
- **`RecruitmentCommunicationTriggerConsumer`**: Intercepts offer delivery, acceptance, and hiring confirmation to trigger candidate and recruiter notifications.
- **`RecruitmentAuditProjectionConsumer`**: Idempotently records an activity stream projection for compliance and reporting.

---

## 3. End-to-End Consumer Processing Flow

```mermaid
sequenceDiagram
    autonumber
    participant Transport as Kafka / Event Bus
    participant Dispatcher as RecruitmentEventDispatcher
    participant Coord as RecruitmentConsumerCoordinator
    participant Inbox as ConsumerInboxService (PostgreSQL)
    participant Consumer as RecruitmentEventConsumer
    participant Domain as Local Domain Repositories

    Transport->>Dispatcher: Ingest EventEnvelope / DomainEvent
    Dispatcher->>Coord: dispatch(consumer, envelope)
    Coord->>Coord: Setup MDC Tracing & Validate Tenant Boundary
    Coord->>Coord: Evaluate AggregateOrderingGuard (Version check)
    Coord->>Inbox: claimExecution(metadata, leaseDuration)
    alt Already Processed (L1/L2 Cache Hit)
        Inbox-->>Coord: ALREADY_PROCESSED
        Coord-->>Dispatcher: Return false (Suppressed)
    else Active Lease Held by Another Worker
        Inbox-->>Coord: CONCURRENT_PROCESSING_ACTIVE
        Coord-->>Dispatcher: Return false (Concurrent safe skip)
    else Claim Acquired (NEW_CLAIMED / RETRY_CLAIMED)
        Inbox-->>Coord: Claim Granted (status=PROCESSING)
        Coord->>Consumer: processEvent(envelope)
        Consumer->>Domain: Execute Domain Mutations (App/Workflow/Audit)
        Domain-->>Consumer: DB Mutations Staged
        Coord->>Inbox: markSuccess(eventId, consumerName)
        Inbox->>Inbox: status=PROCESSED, processed_at=now
        Note over Coord,Domain: Single Local Database Transaction Commits Atomically
        Coord-->>Dispatcher: Return true (Executed Successfully)
    end
```

---

## 4. Architectural Invariants

- **Zero Unclaimed Execution**: Business logic is NEVER executed without first claiming an inbox lease in `outbox_consumer_inbox`.
- **Atomic Local Commit**: Domain mutations and inbox record status updates commit together in a single PostgreSQL database transaction.
- **Transport Decoupling**: If Kafka is temporarily unreachable or disabled, local in-process dispatch functions identically without modifying business consumers.
