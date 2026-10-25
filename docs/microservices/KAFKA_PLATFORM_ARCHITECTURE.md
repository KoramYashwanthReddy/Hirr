# KAFKA PLATFORM ARCHITECTURE

## Module 20: Apache Kafka Broker Topology & Integration Model

---

## 1. Architectural Topology

```
+---------------------------------------------------------------------------------------------------+
|                                      HIRRAPP KAFKA PLATFORM                                       |
|                                                                                                   |
|    Producers                                Broker Cluster (KRaft)                   Consumers     |
|  +-------------------+                      +-----------------------+              +------------+ |
|  | Outbox Relay      | --(acks=all, idemp)->| 3x Broker Nodes       | --(manual)-->| Candidate  | |
|  | (Module 19)       |                      | In-Sync Replicas >= 2 |              | Service    | |
|  +-------------------+                      | Partitions: 3 / Topic |              +------------+ |
|                                             +-----------------------+                             |
|  +-------------------+                                  |                          +------------+ |
|  | Webhook Relay     | ---------------------------------+ ------------------------>| Recruiter  | |
|  +-------------------+                                  |                          | Service    | |
|                                                         v                          +------------+ |
|                                             +-----------------------+                             |
|                                             | Paired Topics         |              +------------+ |
|                                             | - .retry (backoff)    | ------------>| Billing    | |
|                                             | - .dlq   (quarantine) |              | Service    | |
|                                             +-----------------------+              +------------+ |
+---------------------------------------------------------------------------------------------------+
```

---

## 2. Infrastructure Boundaries

1. **Transport-Only Responsibility:** Kafka is the asynchronous message bus. It does not own domain state, enforce business logic, or replace relational databases.
2. **Transaction Separation:** Business transactions commit locally to PostgreSQL (Module 18). Publication to Kafka occurs asynchronously via the Outbox Relay (Module 19). The database transaction NEVER participates in a distributed two-phase commit with Kafka.
3. **Isolation in Development:** Local development and testing utilize an isolated KRaft-mode Kafka broker container on port `9094`, ensuring zero conflict with host port 9092 or production clusters.\n