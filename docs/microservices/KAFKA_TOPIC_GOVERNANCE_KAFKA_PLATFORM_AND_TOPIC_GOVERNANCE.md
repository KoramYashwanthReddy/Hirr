# MODULE 20 — KAFKA PLATFORM & TOPIC GOVERNANCE

## Production-Grade Microservices Migration | Phase D: Data Ownership & Reliable Event Infrastructure

**Module:** 20 of 50  
**Phase:** Phase D — Data Ownership & Reliable Event Infrastructure  
**Status:** PASS  
**Primary Objective:** Establish and implement a secure, governed, observable, and maintainable Kafka platform for HirrApp's service-to-service event communication.  
**Prerequisites:** Module 03 (Contract Registry), Module 18 (Transactional Outbox), Module 19 (Outbox Relay) — All PASS  
**Next Module:** Module 21 — Consumer Inbox, Idempotency & Ordering  

---

## 1. Executive Summary

Module 20 establishes the enterprise Apache Kafka messaging platform for HirrApp. Kafka operates strictly as the decoupled transport infrastructure for asynchronous domain events; business transactions and state ownership remain encapsulated within their respective domain microservices.

### Core Architectural Decisions:
1. **Canonical Topic Governance:** Standardized topic naming pattern `hyrrapp.<domain>.<purpose>.v<ver>[.(retry|dlq)]` with explicit ownership, producers, consumers, and message partition keys.
2. **Durability & Reliability Defaults:** Production producer defaults enforce `acks=all`, `enable.idempotence=true`, `retries=10`, and `max.in.flight.requests.per.connection=5`. Consumers enforce `enable.auto.commit=false` and `auto.offset.reset=earliest` to prevent event loss.
3. **Partitioning & Ordering Guarantees:** Kafka guarantees strict FIFO ordering within each partition. All domain events route using canonical aggregate IDs (e.g., `jobId`, `applicationId`, `interviewId`) as message keys.
4. **Declarative Topic Provisioning:** `KafkaTopicProvisioner` reconciles topics with environment-aware durability (`replication.factor=3`, `min.insync.replicas=2` for production; `1` and `1` for local development).
5. **Security & Credential Protection:** SASL/SCRAM and TLS support with externalized secret configuration and redaction in logs.

---

## 2. Topic Inventory Overview

HirrApp governs 8 primary domain event topics, each accompanied by a paired `.retry` topic and `.dlq` (dead-letter queue) topic (24 total governed topics):

| Primary Topic | Domain Owner | Producing Service | Partition Key | Retention | Paired Failure Topics |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `hyrrapp.jobs.lifecycle.v1` | `JobDomain` | `hyrrapp-job-service` | `jobId` | 7 Days | `.retry`, `.dlq` |
| `hyrrapp.jobs.forms.v1` | `JobDomain` | `hyrrapp-job-service` | `formId` | 7 Days | `.retry`, `.dlq` |
| `hyrrapp.application.pipeline.v1` | `ApplicationDomain` | `hyrrapp-application-service` | `applicationId` | 7 Days | `.retry`, `.dlq` |
| `hyrrapp.interview.lifecycle.v1` | `InterviewDomain` | `hyrrapp-interview-service` | `interviewId` | 7 Days | `.retry`, `.dlq` |
| `hyrrapp.company.lifecycle.v1` | `CompanyDomain` | `hyrrapp-company-service` | `companyId` | 7 Days | `.retry`, `.dlq` |
| `hyrrapp.company.members.v1` | `CompanyDomain` | `hyrrapp-company-service` | `companyId` | 7 Days | `.retry`, `.dlq` |
| `hyrrapp.identity.lifecycle.v1` | `IdentityDomain` | `hyrrapp-identity-service` | `userId` | 7 Days | `.retry`, `.dlq` |
| `hyrrapp.billing.lifecycle.v1` | `BillingDomain` | `hyrrapp-billing-service` | `subscriptionId` | 7 Days | `.retry`, `.dlq` |

---

## 3. Platform Architecture Components

1. **Topic Descriptor:** `com.hyrrapp.common.kafka.KafkaTopicDescriptor`
2. **Canonical Topic Registry:** `com.hyrrapp.common.kafka.KafkaTopicRegistry`
3. **Platform Properties & Configuration Builder:** `com.hyrrapp.common.kafka.KafkaPlatformProperties`
4. **Declarative Topic Provisioner:** `com.hyrrapp.common.kafka.KafkaTopicProvisioner` & `TopicProvisioningPlan`
5. **Actuator Health Contributor:** `com.hyrrapp.common.kafka.KafkaPlatformHealthIndicator`
6. **Local Isolated KRaft Broker:** `docker-compose.microservices.yml` (`kafka-services` container on port 9094)\n