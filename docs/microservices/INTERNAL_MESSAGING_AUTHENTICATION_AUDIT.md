# INTERNAL MESSAGING AUTHENTICATION AUDIT

**Document Version:** 1.0.0  
**Effective Date:** 2026-10-24  
**Applies To:** Apache Kafka, Outbox Messaging, and Asynchronous Event Pipelines  

---

## 1. Executive Summary

Asynchronous event-driven communication in HirrApp is mediated via Apache Kafka and the transactional outbox pattern defined in Module 06 ([`EventEnvelope`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/event/EventEnvelope.java)).

This audit documents the current authentication baseline of message producers and consumers, distinguishes transport security from event authorization, and establishes the platform roadmap for Kafka security hardening in dedicated messaging modules.

---

## 2. Current Messaging Security Baseline

| Area | Verified Current State | Security Analysis |
| :--- | :--- | :--- |
| **Broker Transport** | PLAINTEXT (Local Dev / Test) / SSL (Target Prod) | Local development uses standard broker bindings; production profiles require TLS/SSL encryption. |
| **Client Authentication** | Anonymous / SASL-SCRAM-512 (Production Config) | Production Kafka brokers require SASL-SCRAM-512 authenticated service accounts. |
| **Event Producer Identity** | Explicitly declared in `EventEnvelope.producer` | Every domain event carries its authoritative producing service identifier (e.g. `hyrrapp-billing-service`). |
| **Correlation & Tracing** | Embedded in `EventEnvelope.correlationId` | W3C traceparent and correlation IDs propagate end-to-end through event headers. |
| **Tenant Context** | Embedded in `EventEnvelope.tenantId` | Multi-tenant isolation is preserved asynchronously. |

---

## 3. Separation of Concerns: Broker Auth vs. Event Authorization

1. **Broker Authentication:** Proves to the Kafka cluster that a connecting client is an authorized microservice workload (via SASL/mTLS).
2. **Topic ACLs:** Restricts which microservice service accounts have produce or consume access to specific topics (e.g. only `billing-service` can write to `hyrrapp.billing.events.v1`).
3. **Consumer Business Authorization:** Receiving consumers do NOT automatically trust incoming payloads; consumers validate event schemas against canonical contracts ([`EventEnvelope`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/event/EventEnvelope.java)) and enforce tenant-scoped processing.

---

## 4. Dependencies for Future Modules

* **Module 20+ (Kafka Platform & Event Infrastructure):** Full deployment of SASL-SCRAM / mTLS brokers and mutual Kafka TLS authentication.
* **Module 21+ (Event Sagas & Outbox Governance):** Strict Kafka schema registry validation and consumer idempotency inbox filters.
