# Module 15 — Prerequisite and Repository Architecture Audit

## 1. Executive Summary
This audit validates the real implementation state across HirrApp's microservices prior to implementing **Module 15 — Search Ingestion Workers and Idempotent Indexing**.

Every prerequisite was checked against real code files, dependency trees, and build passes.

---

## 2. Prerequisite Review Matrix

| Prerequisite | Required Evidence | Actual Repository Status | Evidence File Path / Details |
| :--- | :--- | :---: | :--- |
| **Canonical Event Contract** | Verified schema, version, identity, and validation | **VERIFIED** | `SearchOutboxEventContract.java` in `hyrrapp-common` |
| **Kafka Topic Configuration** | Verified topic names, keys, and DLT routing | **VERIFIED** | `HuspKafkaTopicCatalog.java` in `hyrrapp-common` |
| **Deterministic Partition Key** | Partition key format (`tenantId:aggregateId`) | **VERIFIED** | `HuspKafkaKeyBuilder.java` in `hyrrapp-common` |
| **Transactional Outbox Publisher** | Verified delivery confirmation before status change | **VERIFIED** | `JobSearchOutboxPublisher.java` in `hyrrapp-jobs-service` |
| **Canonical Search Document** | Document envelope, attributes, validation | **VERIFIED** | `SearchDocumentEnvelope.java`, `SearchDocumentId.java` |
| **Domain Document Mappings** | Domain-specific mappings and eligibility | **VERIFIED** | `JobSearchDocumentMapper.java`, `CandidateSearchDocumentMapper.java` |
| **Multi-Tenant Index Registry** | Write aliases, index lifecycle, routing | **VERIFIED** | `CanonicalIndexRegistry.java` in `hyrrapp-search-service` |
| **Historical Backfill Indexer** | Bulk indexing, error classification | **VERIFIED** | `HistoricalBatchIndexer.java` in `hyrrapp-search-service` |
| **OpenSearch 2.x Integration** | Java client, aliases, and error handling | **VERIFIED** | `OpenSearchConfig.java`, `OpenSearchProperties.java` |
| **PostgreSQL Projection & Ledger** | Projection repository & inbox event tracking | **VERIFIED** | `JobSearchProjectionRepository.java`, `SearchInboxEventRepository.java` |
| **Embedded Broker Testing** | In-process Kafka broker for integration tests | **VERIFIED** | `@EmbeddedKafka` in `spring-kafka-test:4.1.1` |

---

## 3. Microservice Dependency & Infrastructure Baseline
* **Java Version**: 21 (Amazon Corretto / Temurin baseline)
* **Spring Boot**: `spring-boot-starter-parent:4.1.1`
* **Spring Kafka**: Managed version `4.1.1`
* **Kafka Clients**: Managed version `4.2.1`
* **OpenSearch Client**: `opensearch-java:2.13.0`
* **Docker Infrastructure**: `docker-compose.microservices.yml` defines:
  * `kafka-services` (CP Kafka 7.6.0 KRaft mode, port 9094 external, 9092 internal)
  * `opensearch-services` (OpenSearch 2.13.0, port 9200)
  * `postgres-services` (PostgreSQL 16, port 5432)

