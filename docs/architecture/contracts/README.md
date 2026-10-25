# HirrApp API & Event Contract Registry
## Central Governance Registry for Microservices REST Contracts, Domain Events, and Compatibility Policies

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** CONTRACT-REGISTRY-ROOT  
**Module:** 03 of 50 — API & Event Contract Registry  
**Phase:** Architecture, Planning & Migration Safety  
**Status:** Canonical Reference (Architecture Approved)  
**Last Updated:** 2026-10-24  

---

## 1. Registry Purpose and Governance Standard

This Contract Registry serves as the authoritative source of truth for all synchronous REST APIs, asynchronous Apache Kafka domain events, inter-service security standards, and schema evolution rules across HirrApp's 13 target microservices.

During the **Strangler Fig migration**, this registry guarantees:
1. **Contract Invariant:** No service may alter an exposed endpoint or event payload without backward compatibility or explicit deprecation windows.
2. **Decoupled Evolution:** Producer and consumer services evolve independently without lock-step deployments.
3. **Evidence-Grounded Classification:** Implemented endpoints are explicitly separated from proposed microservice integration contracts.
4. **Single-Writer Enforcement:** Every API command and domain event has exactly one authoritative domain owner.

---

## 2. Directory Navigation & Artifact Index

| Document / Artifact | Scope & Description | Target Audience |
|---|---|---|
| [`API_CONTRACT_REGISTRY.md`](API_CONTRACT_REGISTRY.md) | Exhaustive inventory of existing monolith REST APIs and proposed inter-service `/internal/v1/*` contracts. | Gateway Engineers, Backend Developers |
| [`EVENT_CONTRACT_REGISTRY.md`](EVENT_CONTRACT_REGISTRY.md) | Canonical registry of Kafka domain events, topic topologies, partition keys, schema versions, and payloads. | Event-Driven & Kafka Engineers |
| [`SERVICE_COMMUNICATION_MATRIX.md`](SERVICE_COMMUNICATION_MATRIX.md) | Complete mapping of cross-domain workflows, transport choices (Sync REST vs Async Kafka), timeouts, and fallbacks. | Solutions Architects, SREs |
| [`CONTRACT_VERSIONING_POLICY.md`](CONTRACT_VERSIONING_POLICY.md) | Semantic versioning rules, URI conventions, additive evolution rules, and deprecation/sunset lifecycle. | API Governance, Tech Leads |
| [`API_SECURITY_CONTRACT.md`](API_SECURITY_CONTRACT.md) | JWT claim propagation (`X-Auth-User-Id`), internal HMAC/mTLS headers, untrusted header stripping, and RBAC. | Security Engineers, Gateway Leads |
| [`ERROR_RESPONSE_CONTRACT.md`](ERROR_RESPONSE_CONTRACT.md) | Standardized RFC 9457 / `ErrorResponse` schema, machine-readable `ErrorCode` enum, and status code mappings. | Frontend & Backend Engineers |
| [`CONTRACT_COMPATIBILITY_POLICY.md`](CONTRACT_COMPATIBILITY_POLICY.md) | Binary breaking vs non-breaking classification, forward/backward compatibility, and schema validation. | CI/CD, QA & Automation Leads |
| [`CONTRACT_TESTING_STRATEGY.md`](CONTRACT_TESTING_STRATEGY.md) | Spring Cloud Contract / Pact testing specifications, outbox verification, and schema regression suites. | QA, Test Automation Engineers |
| [`DYNAMIC_JOB_FORM_CONTRACT.md`](DYNAMIC_JOB_FORM_CONTRACT.md) | Dynamic Form Engine contract: question schema, published version immutability, answer snapshotting, and validation API. | Form Engine & Application Leads |
| [`schemas/openapi/internal-api-v1.yaml`](schemas/openapi/internal-api-v1.yaml) | Machine-readable OpenAPI 3.1 specification for proposed inter-service `/internal/v1/*` communication. | Feign Client Generators, Mock Servers |
| [`schemas/events/`](schemas/events/) | Machine-readable JSON Schemas for core domain events (`JobPublished`, `ApplicationSubmitted`, etc.). | Kafka Schema Validators |
| [`API_CONTRACT_REGISTRY_COMPLETION_REPORT.md`](API_CONTRACT_REGISTRY_COMPLETION_REPORT.md) | Verification report, acceptance criteria evaluation, and transition to Module 04. | Project Stakeholders |

---

## 3. Contract Classification Taxonomy

Every contract within this registry is assigned one of five explicit lifecycle states:

```mermaid
stateDiagram-v2
    [*] --> PROPOSED: Architecture Defined (Mod 02/03)
    PROPOSED --> IMPLEMENTED: Service Extraction & Tests Pass
    IMPLEMENTED --> DEPRECATED: New Contract Version Introduced
    DEPRECATED --> SUNSET: Deprecation Window Elapsed (>= 90 Days)
    SUNSET --> [*]
    PROPOSED --> BLOCKED: Awaiting Dependency / Domain Resolution
```

1. **`IMPLEMENTED`:** Verified in active production code with working controllers, serializers, and integration tests.
2. **`PROPOSED`:** Architecturally approved contract required for future service boundary extraction; not yet live in production.
3. **`PARTIAL`:** Implemented in the monolith but requires adapter refactoring for microservices compatibility.
4. **`DEPRECATED`:** Scheduled for decommissioning with a documented migration path for clients.
5. **`BLOCKED`:** Requires prerequisite refactoring (e.g. database separation or P0 coupling removal).
