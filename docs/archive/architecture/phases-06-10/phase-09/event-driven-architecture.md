# Module 09 — Event-Driven Architecture & Messaging Foundation

## 1. Executive Summary

As HirrApp progresses toward independently deployable microservices along its 50-module migration roadmap, asynchronous event-driven communication becomes essential for decoupling business domains, ensuring transactional boundaries, and supporting horizontal scalability.

Module 09 establishes the formal **Event-Driven Communication, Versioned Event Contracts, Message Broker Integration, and Schema Governance Foundation**. 

### Critical Architectural Principle
> **An event broker is not a substitute for service ownership, authentication, authorization, or reliable database transactions.**

The event-driven infrastructure implemented in Module 09 strictly respects domain ownership, enforces tenant boundary isolation, guarantees sensitive data redaction, defines schema compatibility rules, and clearly delineates delivery guarantees versus crash-window limitations.

---

## 2. Existing Messaging Infrastructure Audit

The repository inspection revealed two distinct messaging mechanisms already present in the codebase:

1. **`EnterpriseEventBus` (`com.hyrrapp.common.event.EnterpriseEventBus`)**:
   - An in-process, thread-safe asynchronous event dispatcher designed for decoupled communication within monolithic boundaries and local development/testing without requiring an external cluster.
   - Provides transaction-aware post-commit publishing (`TransactionSynchronization.afterCommit`), multi-tenant context propagation (`TenantContextHolder`), W3C trace correlation (`CorrelationContext`), idempotency deduplication (`EventIdempotencyGuard`), exponential retry backoff, and dead-letter quarantine (`DefaultEventQuarantineRegistry`).
2. **Apache Kafka Platform Integration (`com.hyrrapp.common.kafka.*`)**:
   - Platform properties (`KafkaPlatformProperties`), canonical topic registry (`KafkaTopicRegistry`), topic provisioner (`KafkaTopicProvisioner`), health indicator (`KafkaPlatformHealthIndicator`), and consumer adapter (`ReliableKafkaConsumerAdapter`).
   - Standardized topic naming governance: `hyrrapp.<domain>.<purpose>.v<ver>` with paired `.retry` and `.dlq` topics.
   - Robust client reliability configuration: `acks=all`, `enable.idempotence=true`, `enable.auto.commit=false`.

---

## 3. Broker Selection & Architecture Decision

### 3.1 Evaluation Matrix

| Criteria | Apache Kafka (Selected Distributed Broker) | RabbitMQ (AMQP) | Redis Streams / PubSub | In-Process EventBus (Local/Monolith) |
| :--- | :--- | :--- | :--- | :--- |
| **Persistence & Replayability** | **Append-only partitioned commit log** with configurable retention (e.g. 7 days). Complete event replay support. | Queue-based destruction upon ACK; replay requires complex DLQ reprocessing. | Limited memory-bound retention; stream trimming required. | In-memory only; non-durable across process restarts. |
| **Ordering Guarantees** | **Strict total order per partition key** (e.g. `jobId`, `applicationId`, `tenantId`). | Per-queue FIFO, but out-of-order upon concurrency and consumer redeliveries. | Stream-ordered, but limited multi-partitioning semantics. | Thread-pool dependent. |
| **Throughput & Fanout** | **Extremely high throughput** (millions msg/sec). Zero-cost fanout via distinct Consumer Groups. | Moderate throughput; queue duplication for fanout. | High throughput, but memory-constrained. | In-memory JVM throughput. |
| **Schema Governance** | Native alignment with schema validation and versioned event envelopes. | Message payloads treated as opaque blobs. | Opaque string/hash payloads. | Strongly typed Java generics + JSON Schema. |
| **Operational Fit** | Aligns with enterprise microservices, event sourcing, analytics, and audit requirements. | Good for simple task queues, but less suited for immutable event logs. | Cache-layer coupling; prone to evictions under pressure. | **Zero infrastructure dependency for unit/integration tests**. |

### 3.2 Architectural Decision: Hybrid Dual-Layer Messaging

HirrApp adopts a **Hybrid Dual-Layer Messaging Strategy**:
1. **Primary Distributed Broker**: **Apache Kafka** is designated as the authoritative distributed messaging backbone for cross-service events between independently deployed services (`hyrrapp-gateway`, `hyrrapp-jobs-service`, `hyrrapp-application-service`, `hyrrapp-billing-service`, `hyrrapp-notification-service`).
2. **In-Process Local/Monolith Bus**: **`EnterpriseEventBus`** serves in-process domain events within `hirrapp-monolith` and allows local development and automated CI unit/contract tests to run without requiring a live Kafka broker cluster online.

---

## 4. Producer and Consumer Boundaries

```mermaid
flowchart TD
    subgraph ProducerBoundary ["Producer Service Boundary (e.g., hyrrapp-job-service)"]
        CMD[Business Command / REST API] --> TX[PostgreSQL DB Transaction]
        TX --> ENVELOPE[Construct EventEnvelope]
        ENVELOPE --> VAL[Validate via EventSchemaValidator]
        VAL --> PUB[Publish to EventBus / KafkaProducer]
    end

    subgraph KafkaPlatform ["Apache Kafka Cluster / EnterpriseEventBus"]
        PUB --> TOPIC["Topic: hyrrapp.jobs.lifecycle.v1\n(Partition Key: jobId)"]
        TOPIC -. Transient Failure .-> RETRY["Topic: hyrrapp.jobs.lifecycle.v1.retry"]
        RETRY -. Exhausted Retries .-> DLQ["Topic: hyrrapp.jobs.lifecycle.v1.dlq"]
    end

    subgraph ConsumerBoundary ["Consumer Service Boundary (e.g., hyrrapp-notification-service)"]
        TOPIC --> CONSUMER[Reliable Consumer Adapter]
        CONSUMER --> IDEMP{IdempotencyGuard\nAlready Processed?}
        IDEMP -- Yes --> SKIP[Acknowledge & Skip]
        IDEMP -- No --> CTX[Bind Tenant & Correlation Context]
        CTX --> HANDLER[Execute Business Listener]
        HANDLER --> COMMIT[Commit Kafka Offset / Acknowledge]
    end
```

### 4.1 Synchronous vs. Asynchronous Communication Decision Rules

| Interaction Type | Recommended Protocol | Justification | Examples |
| :--- | :--- | :--- | :--- |
| **Query / Read Operations** | Synchronous REST (via Gateway/DNS) | Immediate consistency required; caller expects prompt response data. | Fetch job details, candidate profile lookup, subscription tier check. |
| **Command with Immediate Result** | Synchronous REST | Caller requires immediate authoritative confirmation. | User login, form submission validation, payment initiation. |
| **Domain State Changes & Side Effects** | **Asynchronous Event-Driven** | Decouples caller from downstream side effects; improves resilience. | `job.published`, `application.submitted`, `interview.scheduled`. |
| **High-Volume Notification & Analytics** | **Asynchronous Event-Driven** | Buffering prevents traffic spikes from degrading transactional databases. | Email alerts, candidate notifications, audit logs, analytics counters. |

---

## 5. Security & Operational Assumptions

1. **Authentication**: Kafka client connections utilize SASL/SCRAM-SHA-512 or mutual TLS (mTLS). In local test mode, fallback is enabled.
2. **Zero Plaintext Secrets**: Broker passwords, truststore credentials, and keystore passwords must be delivered via environment variables conforming to Module 07 secrets management.
3. **Tenant Boundary Protection**: `tenantId` is stamped into the event envelope from the authoritative business session and restored on the consumer side before listener invocation.
4. **Data Minimization**: Passwords, hashes, authentication tokens, and payment card numbers are strictly prohibited from event payloads.

