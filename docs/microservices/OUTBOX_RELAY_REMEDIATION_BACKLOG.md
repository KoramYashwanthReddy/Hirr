# MODULE 19 REMEDIATION BACKLOG

## Outbox Relay, Retry & Poison-Event Handling

**Current Status:** All Phase D Module 19 requirements satisfied. Zero blocking defects.

---

## Backlog Items & Future Phase Dependencies

| ID | Item Description | Severity | Target Module | Mitigation / Status |
| :--- | :--- | :---: | :---: | :--- |
| **REM-19-01** | Provision multi-broker Kafka cluster and partition topology | Medium | Module 20 | Outbox relay supports external Kafka broker through `OutboxKafkaPublisher` interface. |
| **REM-19-02** | Schema Registry integration for Avro/JSON schema validation | Low | Module 20 | Event versioning is enforced via `eventVersion` in CloudEvents envelope. |
| **REM-19-03** | Consumer Inbox table and duplicate suppression | High | Module 21 | Outbox relay preserves stable `eventId` across all retries and replays. |\n