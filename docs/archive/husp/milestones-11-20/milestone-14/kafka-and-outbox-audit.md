# Module 14 — Kafka Infrastructure and Outbox Integration Audit

## 1. Executive Summary
This audit inspects the real repository state of Apache Kafka infrastructure, Spring Kafka libraries, transactional outbox implementations, and environment configurations in HirrApp as established by Modules 01 through 13.

Every claim is grounded in actual file paths, dependency trees, and executable code.

---

## 2. Infrastructure and Dependency Audit

### 2.1 Kafka Client and Spring Kafka Versions
* **Spring Boot Parent**: `spring-boot-starter-parent:4.1.1` in parent `pom.xml` and `services/pom.xml`.
* **Spring Kafka Version**: Evaluated via Maven POM property `spring-kafka.version` = `4.1.1`.
* **Kafka Client Version**: Evaluated via Maven POM property `kafka.version` = `4.2.1`.
* **Service Adoption**:
  * Prior to Module 14, no microservice declared `spring-kafka` in its local `pom.xml`.
  * In Module 14, `spring-kafka` (4.1.1) and `spring-kafka-test` (4.1.1) were introduced into `services/hyrrapp-jobs-service/pom.xml` without version overrides, inheriting fully tested and managed versions from the parent reactor.
* **Architecture Rules Validation**:
  * Enforcer plugin (`maven-enforcer-plugin:3.5.0`) passed cleanly: Java 21, Maven 3.8.0+, banned dependency exclusions, and duplicate POM dependency rules all satisfied.

### 2.2 Broker Infrastructure in Local and Deployment Environments
* **Docker Compose Definition**: Located in `docker-compose.microservices.yml` (lines 56–86):
  * **Service**: `kafka-services`
  * **Container Name**: `hyrrapp-services-kafka`
  * **Image**: `confluentinc/cp-kafka:7.6.0`
  * **Mode**: KRaft Mode (`KAFKA_PROCESS_ROLES: 'broker,controller'`, no ZooKeeper required)
  * **Internal Listener**: `PLAINTEXT://kafka-services:9092`
  * **External Listener**: `EXTERNAL://localhost:9094`
  * **Controller Listener**: `CONTROLLER://kafka-services:29093`
  * **Replication / ISR**: Single node configuration (`KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1`, `KAFKA_TRANSACTION_STATE_LOG_MIN_ISR: 1`)
  * **Health Check**: `kafka-topics --bootstrap-server localhost:9092 --list`
* **Local Development Environment**:
  * Local host machine lacks a persistent running Kafka broker daemon.
  * Verified using Spring Kafka test utilities (`@EmbeddedKafka`) providing in-process KRaft brokers for reliable integration testing.

---

## 3. Module 13 Outbox Implementation State

* **Location of Contracts**: `services/hyrrapp-common/src/main/java/com/hyrrapp/common/search/outbox/`
  * `SearchOutboxAction.java`: `CREATED`, `UPDATED`, `STATUS_CHANGED`, `VISIBILITY_CHANGED`, `DELETED`.
  * `SearchOutboxStatus.java`: `PENDING`, `PUBLISHED`, `FAILED`.
  * `SearchOutboxPayload.java`: Sanitized JSON map rejecting sensitive keys (`password`, `jwt_token`, `client_secret`, etc.).
  * `SearchOutboxEventContract.java`: CloudEvents-compatible record with validation.
* **Authoritative Implementation**: `services/hyrrapp-jobs-service/src/main/java/com/hyrrapp/jobs/outbox/`
  * `JobSearchOutboxEvent.java`: JPA entity mapped to `job_search_outbox_events` table with composite indexes on `(status, created_at)` and `(tenant_id, aggregate_id)`. Added `retryCount` in Module 14.
  * `JobSearchOutboxEventRepository.java`: Spring Data repository querying by `status` and `createdAt`.
  * `JobSearchOutboxService.java`: Atomic local persistence alongside `JobPosting` in `JobServiceImpl`.

---

## 4. Status Classification Matrix

| Capability / Artifact | Status | Repository Evidence |
| :--- | :---: | :--- |
| Spring Kafka Dependencies | **Implemented & Verified** | `services/hyrrapp-jobs-service/pom.xml` (v4.1.1) |
| Containerized KRaft Broker | **Implemented & Verified** | `docker-compose.microservices.yml` (`kafka-services` port 9094) |
| Outbox Entity and Schema | **Implemented & Verified** | `JobSearchOutboxEvent.java`, `job_search_outbox_events` table |
| Outbox Contract & Envelopes | **Implemented & Verified** | `SearchOutboxEventContract.java` in `hyrrapp-common` |
| Topic Catalog & Naming Conventions | **Implemented & Verified** | `HuspKafkaTopicCatalog.java` in `hyrrapp-common` |
| Deterministic Key Partitioning | **Implemented & Verified** | `HuspKafkaKeyBuilder.java` in `hyrrapp-common` |
| Producer Durability Config (`acks=all`) | **Implemented & Verified** | `JobSearchKafkaProducerConfig.java` in `hyrrapp-jobs-service` |
| Declarative Topic Provisioning | **Implemented & Verified** | `JobSearchKafkaTopicConfig.java` in `hyrrapp-jobs-service` |
| Outbox-to-Kafka Relay Component | **Implemented & Verified** | `JobSearchOutboxPublisher.java` in `hyrrapp-jobs-service` |
| Search Ingestion Consumer Workers | **Deferred (Module 15)** | Deliberately excluded; belongs to Phase 3 Module 15 |
| OpenSearch Bulk Indexing Pipeline | **Deferred (Module 15)** | Deliberately excluded; belongs to Phase 3 Module 15 |

