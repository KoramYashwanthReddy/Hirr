# MODULE 04: APACHE KAFKA BROKER AND CLIENT VALIDATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 04 — Search Development Environment and Dependency Validation  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Broker Specification & Configuration Review

- **Broker Image**: `confluentinc/cp-kafka:7.6.0` (KRaft Mode / ZooKeeper-less)
- **Container Name**: `hyrrapp-services-kafka`
- **Internal Docker Listener**: `kafka-services:9092`
- **External Host Listener**: `127.0.0.1:9094`
- **Cluster ID**: `MkU3OEVBNTcwNTJENDM2Qk`

---

## 2. Port Protection & Non-Interference

The standard Kafka broker port `9092` is not exposed on the host machine. Instead:
- Container published port is strictly mapped to `127.0.0.1:9094:9094`.
- Host port scan confirms `9092` and `9094` are completely free.
- Prevents conflicts with any existing enterprise Kafka brokers.

---

## 3. Spring Boot Kafka Integration Status

In `hyrrapp-search-service`:
- **Current Status**: Kafka client consumer dependencies are scheduled for **Module 17 (Asynchronous Search Event Ingestion)**.
- **Current Ingestion Path**: Search indexing events are accepted via internal authenticated REST endpoint (`POST /api/v1/internal/search/index-event`) and recorded in `search_inbox_event`.
- **Configuration Parsing**: `SPRING_KAFKA_BOOTSTRAP_SERVERS` property placeholder is documented in `application.yaml` and `.env.example`.
- **Live Connectivity**: Inactive until Module 17 implementation.

