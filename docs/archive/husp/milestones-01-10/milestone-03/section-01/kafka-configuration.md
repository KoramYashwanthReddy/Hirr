# MODULE 03: APACHE KAFKA EVENT BACKBONE CONFIGURATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 03 — Search Infrastructure and Environment Configuration  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Architectural Purpose of Kafka in HUSP

Apache Kafka serves as the **asynchronous event backbone** for change event propagation between primary recruitment domain services (Jobs, Candidates, Companies, Applications) and the search indexing pipelines:
1. **Domain Event Stream**: Captures state change events (`JOB_POSTED`, `JOB_UPDATED`, `JOB_CLOSED`, `CANDIDATE_PROFILE_UPDATED`, `COMPANY_VERIFIED`).
2. **Decoupled Ingestion**: Prevents search indexing latencies from impacting user-facing write transactions in primary services.
3. **Replayability**: Enables rebuilding or backfilling OpenSearch indices from scratch by replaying compacted Kafka topic partitions.

---

## 2. Broker Configuration (KRaft Mode)

HUSP utilizes Apache Kafka 7.6.0 running in **KRaft mode (ZooKeeper-less)**:
```yaml
  kafka-services:
    image: confluentinc/cp-kafka:7.6.0
    container_name: hyrrapp-services-kafka
    networks:
      - hyrrapp-ms-net
    ports:
      - "127.0.0.1:9094:9094"
    environment:
      KAFKA_NODE_ID: 1
      KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: 'CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT,EXTERNAL:PLAINTEXT'
      KAFKA_ADVERTISED_LISTENERS: 'PLAINTEXT://kafka-services:9092,EXTERNAL://localhost:9094'
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
      KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS: 0
      KAFKA_TRANSACTION_STATE_LOG_MIN_ISR: 1
      KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR: 1
      KAFKA_PROCESS_ROLES: 'broker,controller'
      KAFKA_CONTROLLER_QUORUM_VOTERS: '1@kafka-services:29093'
      KAFKA_LISTENERS: 'PLAINTEXT://0.0.0.0:9092,CONTROLLER://0.0.0.0:29093,EXTERNAL://0.0.0.0:9094'
      KAFKA_INTER_BROKER_LISTENER_NAME: 'PLAINTEXT'
      KAFKA_CONTROLLER_LISTENER_NAMES: 'CONTROLLER'
      KAFKA_LOG_DIRS: '/tmp/kraft-combined-logs'
      CLUSTER_ID: 'MkU3OEVBNTcwNTJENDM2Qk'
    healthcheck:
      test: ["CMD", "kafka-topics", "--bootstrap-server", "localhost:9092", "--list"]
      interval: 15s
      timeout: 10s
      retries: 5
      start_period: 20s
    restart: unless-stopped
```

### Key Network & Port Boundaries:
- **Internal Docker Listener**: `kafka-services:9092` for inter-container communication across `hyrrapp-ms-net`.
- **External Host Listener**: `127.0.0.1:9094` for local developer host access (protecting standard host port `9092`).
- **Controller Listener**: `29093` for KRaft quorum replication.

---

## 3. Canonical Search Topics

The future indexing pipeline (Modules 17–20) subscribes to the following standardized topic naming conventions:
- `hyrrapp.search.events.jobs` (Partitioned by `job_id`)
- `hyrrapp.search.events.candidates` (Partitioned by `candidate_id`)
- `hyrrapp.search.events.companies` (Partitioned by `company_id`)
- `hyrrapp.search.events.reindex-commands` (Compacted partition control)

---

## 4. Consumer Group Invariants

1. **Consumer Group ID**: `hyrrapp-search-indexing-group`
2. **Auto Offset Reset**: `earliest` (ensures zero data loss upon initial consumer deployment)
3. **Enable Auto Commit**: `false` (manual offset acknowledgment after successful projection/index write)
4. **Concurrency**: 3 worker consumer threads per topic partition.

