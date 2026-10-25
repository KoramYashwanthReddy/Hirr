# Microservices Contract Testing Strategy
## Comprehensive Testing Blueprint for REST Endpoints, Event Streams, and Form Engine Compatibility

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** CONTRACT-REGISTRY-TESTING  
**Module:** 03 of 50 — API & Event Contract Registry  
**Status:** Canonical Reference  

---

## 1. Testing Pyramid & Contract Validation Layers

In an autonomous microservices architecture, end-to-end integration tests involving 13 running services are slow, flaky, and expensive. HirrApp adopts **Consumer-Driven Contract Testing (CDC)** via WireMock and Spring Cloud Contract:

```mermaid
flowchart TD
    subgraph Contract Testing Pyramid
        Unit[Layer 1: Unit & Serialization Tests<br/>Jackson @JsonTest, Schema Validation]
        Contract[Layer 2: Consumer-Driven Contract Tests<br/>WireMock Stubs, Feign Client Verification]
        Component[Layer 3: Isolated Service Component Tests<br/>@SpringBootTest with In-Memory DB & Embedded Kafka]
        E2E[Layer 4: Smoke E2E Tests on Gateway<br/>Critical Happy-Path Verification]
    end

    Unit --> Contract
    Contract --> Component
    Component --> E2E
```

---

## 2. REST API Contract Testing Blueprint

### 2.1 Provider Verification Tests
Every service providing an internal endpoint (e.g. `hyrrapp-job-service` exposing `/internal/v1/jobs/{id}/form-schema`) runs contract tests verifying:
1. **Schema Compliance:** The generated response JSON strictly validates against the OpenAPI specification.
2. **Mandatory vs Optional Fields:** All non-null database fields are present in the response DTO.
3. **Error Response Format:** 4xx and 5xx outcomes return `ErrorResponse` with proper `code` and `fieldErrors`.

### 2.2 Consumer Feign Client Tests (WireMock)
Consumer services (e.g. `hyrrapp-application-service` calling `JobFormInternalClient`) test their Feign clients against simulated WireMock stubs:
- Verify that deserialization succeeds even if the stub response contains extra unexpected fields.
- Verify that 404 responses trigger `ResourceNotFoundException`.
- Verify that connection timeouts trigger Resilience4j circuit breakers and return safe fallback data.

---

## 3. Kafka Domain Event Contract Testing Blueprint

### 3.1 Producer Serialization & Schema Validation Tests
For each event emitted by a service:
1. **Envelope Validation:** Assert that `eventId`, `eventType`, `eventVersion`, `occurredAt`, `producer`, and `correlationId` are non-null.
2. **JSON Schema Conformance:** Validate the serialized JSON against the authoritative schema under `schemas/events/*.json`.
3. **Outbox Persistence:** Assert that the event is written to `outbox_events` in the same database transaction.

### 3.2 Consumer Deserialization & Robustness Tests
For each event consumed:
1. **Unknown Field Tolerance Test:** Feed the consumer an event containing synthetic fields (`futureFieldX: "unexpected"`). Assert zero exceptions thrown and successful processing.
2. **Idempotent Deduplication Test:** Deliver the exact same `eventId` twice. Assert that the business handler executes exactly once and records the ID in `consumer_inbox`.
3. **Poison Message Test:** Deliver a malformed event. Assert that the consumer retries with backoff and routes to the dead-letter topic (`*.DLT`) without blocking the partition.

---

## 4. Dynamic Job Form Engine Contract Test Suites

To ensure that changes to job question definitions never break candidate applications or historical data, the following specific test suites are mandatory:

| Test ID | Test Scenario | Expected Outcome |
|---|---|---|
| `TEST-FORM-001` | Retrieve Published Form Schema for Active Job | Returns `JobFormVersionDto` with status `PUBLISHED` and complete field list. |
| `TEST-FORM-002` | Validate Candidate Submission with Missing Required Field | Returns `valid = false` with `fieldErrors` identifying the missing field. |
| `TEST-FORM-003` | Validate Candidate Submission with Invalid Regex Pattern | Returns `valid = false` explaining regex mismatch. |
| `TEST-FORM-004` | Conditional Question Hidden Submission | When trigger field is false, dependent field is ignored and validation passes. |
| `TEST-FORM-005` | Historical Application Re-hydration | Given an application submitted against Version 1, and job now has Version 2, application answers render accurately using Version 1 schema. |
| `TEST-FORM-006` | Schema Version Immutability | Attempting to update a `PUBLISHED` form version row directly throws an exception. |

---

## 5. Execution Invariants & Environmental Safety

1. **Host Database Protection:** Contract test suites NEVER execute against host PostgreSQL on port 5432. All tests run in-memory (H2) or against explicitly isolated ephemeral containers.
2. **Zero Live Kafka Dependency in CI:** Event contract validation tests utilize `EmbeddedKafka` or mock producers, ensuring tests run in isolated offline environments.
