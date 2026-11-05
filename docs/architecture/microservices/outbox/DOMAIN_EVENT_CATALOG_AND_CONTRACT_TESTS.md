# MODULE 22 — DOMAIN EVENT CATALOG & CONTRACT TESTS
## Production-Grade Event Governance for HirrApp Microservices

**Project:** HirrApp
**Phase:** D — Data Ownership & Reliable Event Infrastructure
**Module:** 22 of 50
**Status:** COMPLETE (PASS)
**Technology Stack:** Java 21, Spring Boot, Spring Kafka, CloudEvents Envelope, Jackson Polymorphic Deserialization, JUnit 5, AssertJ

---

### Executive Summary
Module 22 implements production-grade domain event cataloging, schema versioning, and contract-testing governance across HirrApp's microservices ecosystem. It builds directly upon:
* **Module 03:** Event Contract Registry & API Boundaries.
* **Module 18:** Transactional Outbox Schema & Repository.
* **Module 19:** Outbox Relay, Retry & Poison-Event Handling.
* **Module 20:** Kafka Platform & Topic Governance (24 topics, KRaft broker port 9094).
* **Module 21:** Consumer Inbox, Idempotency & Aggregate Ordering (`ConsumerInboxEntity`, `DefaultConsumerInboxService`).

### Key Accomplishments
1. **Canonical Domain Event Catalog (`DomainEventCatalog.java`):**
   * Authoritative inventory of 12 cataloged events (9 implemented/published, 1 deprecated legacy alias, 2 planned).
   * Explicit metadata: unique code, canonical event type, schema version, owning service, consumers, topic mapping, partition key, sensitivity, retention policy.
2. **Strongly Typed Payload Contracts (`com.hyrrapp.common.event.catalog.payload.*`):**
   * `JobPublishedPayload`, `JobFormVersionPublishedPayload`, `ApplicationSubmittedPayload`, `ApplicationStageChangedPayload`, `InterviewScheduledPayload`, `CompanyVerifiedPayload`, `SubscriptionActivatedPayload`, `UserRegisteredPayload`, `NotificationDispatchedPayload`.
3. **CloudEvents Event Envelope & Schema Validator (`EventSchemaValidator.java`):**
   * Structural envelope invariants validated (`eventId`, `eventType`, `occurredAt`, `producer`, `aggregateId`, `payload`).
   * Schema version enforcement against major versions.
   * Additive backward-compatibility (`@JsonIgnoreProperties(ignoreUnknown = true)`).
   * Forbidden sensitive field detection (prevents raw passwords, hashes, API keys, or CVVs from reaching event payloads).
4. **Dynamic Job Form Engine Contract Protection (`DynamicJobFormEventGuard.java`):**
   * Preserves version pinning: `JobPublished` and `ApplicationSubmitted` explicitly reference immutable `formVersionId`.
   * Historical submissions remain bound to their original form version ledger entry and are never silently reinterpreted against newer form versions.
   * Raw custom form schemas and unconstrained PII are prevented from leaking into general event streams.
5. **Producer-Consumer Contract Testing (`Module22DomainEventCatalogAndContractTest.java`):**
   * 21 automated architecture and contract tests across 7 distinct groups (Groups A through G), all executing with 100% PASS without touching protected PostgreSQL port 5432.\n