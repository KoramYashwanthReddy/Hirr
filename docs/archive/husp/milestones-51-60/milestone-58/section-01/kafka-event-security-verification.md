# Kafka Event Security Verification

## 1. Event Backbone Architecture
Kafka serves as the asynchronous event backbone propagating Change Data Capture (CDC) events from PostgreSQL (via Debezium) into the HUSP search ingestion engine (`SearchIngestionWorker`).

### Security Objectives
1. **Tenant Integrity in Events**: Ensure events carry authentic tenant (`companyId`) identifiers.
2. **Zero Sensitive Payload Exposure**: Events must not transport plaintext passwords or unencrypted sensitive identifiers.
3. **Poison-Pill Isolation**: Malformed, malicious, or corrupt event payloads must not halt Kafka consumer group processing or trigger cascading crashes.
4. **Dead-Letter Topic (DLT) Segregation**: Failed events must be quarantined into dedicated dead-letter queues with security logging and investigation alarms.

## 2. Ingestion Defense & DLT Quarantine
* **Deserialization Validation**:
  * Incoming JSON/Avro payloads are validated against strict schema contracts.
  * Payloads lacking mandatory metadata (e.g., entity type, timestamp, tenant ID) fail validation immediately.
* **Dead-Letter Routing**:
  * If a message triggers unrecoverable deserialization errors, it is dispatched to a Dead-Letter Topic (`hyrrapp.search.cdc.dlt`) with error headers.
  * The consumer offset advances safely, preventing head-of-line blocking.
* **Transport Encryption**:
  * Production brokers communicate over TLS (port 9093) with SASL/SCRAM or mTLS authentication.

## 3. Verification Evidence
* `SearchSecurityAuditAndComplianceTest.testKafkaCdcPoisonPillQuarantine` (`TC-58-10`):
  * Verified that corrupt / non-compliant JSON payloads are caught and dispatched to quarantine logic without halting service execution.

