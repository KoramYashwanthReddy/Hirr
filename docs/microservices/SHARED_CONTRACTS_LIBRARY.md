# MODULE 06 — SHARED CONTRACTS LIBRARY: ZERO PERSISTENCE

## HirrApp Microservices Migration — Production-Grade Implementation

**Role:** Principal Java Architect, Senior Spring Boot Engineer, Microservices Platform Engineer, API Governance Specialist  
**Project:** HirrApp (Java 21 LTS, Spring Boot 4.1.1, Apache Maven 3.9.16, Jackson 3.1.5, JUnit 5)  
**Module:** 06 of 50  
**Phase:** Phase B — Build Foundation & Shared Platform  
**Status:** PASS  
**Artifact Coordinates:** `com.hyrrapp.services:hyrrapp-common:0.0.1-SNAPSHOT` (Packaging: `jar`)  

---

## 1. Executive Summary

Module 06 establishes the canonical, versioned, zero-persistence shared contracts foundation for HirrApp microservices. In microservices architectures, the primary failure mode during strangulation is "shared library rot," where common utility modules become dumping grounds for JPA entities, persistence repositories, and runtime business logic, causing tight binary coupling and distributed transaction nightmares.

Module 06 guarantees that all inter-service communication across HirrApp—both synchronous REST and asynchronous Kafka events—is governed by clean, transport-agnostic POJOs and machine-readable schemas. 

The canonical shared library is maintained under the verified artifact `com.hyrrapp.services:hyrrapp-common:0.0.1-SNAPSHOT`. It is packaged as a standard flat library JAR (without Spring Boot executable repackaging) and contains **zero JPA entities, zero Spring Data repositories, zero Hibernate dependencies, zero JDBC drivers, and zero database connection configurations**.

---

## 2. Shared Contracts Architecture & Package Layout

```
services/hyrrapp-common/src/main/java/com/hyrrapp/common/
├── api/                                      <-- Standard Synchronous API Contracts
│   ├── ApiResponse.java                      <-- Canonical generic response envelope
│   ├── ErrorResponse.java                    <-- RFC-7807 inspired standard error structure
│   └── PageResponse.java                     <-- Universal pagination & sorting DTO
├── contract/
│   ├── form/                                 <-- Dynamic Job Form Engine Cross-Service Contracts
│   │   ├── JobFormFieldType.java             <-- Enum of supported question widget types
│   │   ├── ConditionOperator.java            <-- Operators for dynamic question visibility
│   │   ├── JobFormVersionStatus.java         <-- Schema version lifecycle (DRAFT, PUBLISHED, ARCHIVED)
│   │   ├── FieldValidationRules.java         <-- Min/Max/Regex constraint DTO
│   │   ├── FieldConditionalRule.java         <-- Dynamic branching rule DTO
│   │   ├── JobFormFieldDto.java              <-- Single form question definition DTO
│   │   ├── JobFormDto.java                   <-- Job form metadata DTO
│   │   ├── JobFormVersionDto.java            <-- Complete published form version DTO
│   │   ├── JobFormSubmissionValidationRequest.java <-- Cross-service submission validation request
│   │   ├── JobFormValidationResultDto.java   <-- Validation result with sanitized answers
│   │   └── FormAnswerSnapshotDto.java        <-- Immutable candidate submission snapshot DTO
│   ├── event/payload/                        <-- Strongly-Typed Kafka Domain Event Payloads
│   │   ├── JobPublishedEventPayload.java     <-- job.published payload
│   │   ├── JobFormVersionPublishedEventPayload.java <-- job.form.version.published payload
│   │   ├── ApplicationSubmittedEventPayload.java    <-- application.submitted payload
│   │   ├── ApplicationStageChangedEventPayload.java  <-- application.stage.changed payload
│   │   ├── InterviewScheduledEventPayload.java      <-- interview.scheduled payload
│   │   ├── NotificationDispatchedEventPayload.java  <-- notification.dispatched payload
│   │   ├── PaymentCompletedEventPayload.java        <-- billing.payment.completed payload
│   │   └── UserRegisteredEventPayload.java          <-- user.registered payload
│   └── identity/                             <-- Identity & Tenant Context DTOs
│       ├── TenantContextDto.java             <-- Multi-tenancy propagation DTO
│       └── UserPrincipalDto.java             <-- Verified user identity & permission DTO
├── event/
│   └── EventEnvelope.java                    <-- Canonical CloudEvents-inspired envelope
└── exception/
    └── ErrorCode.java                        <-- Standardized machine-readable error codes

services/hyrrapp-common/src/main/resources/contracts/schemas/
├── events/                                   <-- Machine-Readable JSON Schema (Draft 2020-12)
│   ├── job-published-v1.json
│   ├── job-form-version-published-v1.json
│   ├── application-submitted-v1.json
│   ├── interview-scheduled-v1.json
│   └── user-registered-v1.json
└── openapi/                                  <-- Machine-Readable OpenAPI 3.1 Specification
    └── internal-api-v1.yaml
```

---

## 3. Zero-Persistence Architectural Guarantee

### 3.1 Strict Separation of Concerns
1. **Zero Entities:** Not a single class in `com.hyrrapp.common` is annotated with `@Entity`, `@Table`, `@Id`, `@Embeddable`, or `@MappedSuperclass`.
2. **Zero Repositories:** No interface extends `Repository`, `CrudRepository`, or `JpaRepository`.
3. **Zero Database Infrastructure:** `hyrrapp-common` declares no dependencies on `spring-boot-starter-data-jpa`, `hibernate-core`, `postgresql`, `h2`, `HikariCP`, `flyway-core`, or `liquibase-core`.
4. **Spring Data Commons Usage:** The module includes `spring-data-commons` strictly for pagination metadata (`Page`, `Pageable`, `Sort`) used in `PageResponse<T>`, which provides zero relational persistence capabilities.

### 3.2 Automated Enforcement
An automated reflection-based architecture test (`ZeroPersistenceArchitectureTest.java`) scans every compiled class in `com.hyrrapp.common` during `mvn test` to guarantee that no forbidden persistence annotations or repository interfaces are ever introduced.

---

## 4. Dynamic Job Form Engine Cross-Service Contract

The Dynamic Job Form Engine bridges two primary microservices:
* **`hyrrapp-job-service` (Job Domain):** Owns form configuration, question definitions, and schema version publishing.
* **`hyrrapp-application-service` (Application Domain):** Owns candidate application submissions and historical answer snapshots.

### 4.1 Boundary Invariants
1. **Schema Immutability:** Once published, a `JobFormVersionDto` cannot be altered. Changes create a new version ($N + 1$).
2. **Candidate Submission Isolation:** The application domain records candidate answers in `FormAnswerSnapshotDto` referencing `formVersionId = N`. Even if recruiters publish version $N + 1$, candidate review always renders against version $N$.
3. **Cross-Service Validation:** Application submissions are validated via synchronous internal REST using `JobFormSubmissionValidationRequest` and `JobFormValidationResultDto`.

---

## 5. Verification & Test Evidence

All 52 automated tests in `hyrrapp-common` passed with 100% success rate:
* `ZeroPersistenceArchitectureTest`: 4 tests passed.
* `DynamicJobFormContractTest`: 5 tests passed.
* `CanonicalEventEnvelopeAndPayloadsTest`: 5 tests passed.
* `ApiContractAndErrorResponseTest`: 4 tests passed.
* `CommonContractsAndCommunicationTest`: 18 tests passed.
* `Module06ResilienceAndDiscoveryTest`: 16 tests passed.

Furthermore, full multi-module reactor testing across `services/pom.xml` executed **69 tests with 0 failures**, confirming seamless consumption by `hyrrapp-gateway`, `hyrrapp-notification-service`, and `hyrrapp-billing-service`.
