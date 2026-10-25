# MODULE 11 — REMEDIATION BACKLOG

**Project:** HirrApp Microservices Platform  
**Module:** 11 of 50 — Internal Service Authentication  
**Status:** Maintained & Tracked  

---

## 1. Backlog Items

### REM-11-01: Transition to Workload Identity / Asymmetric Key Signatures
* **Severity:** Medium
* **Affected Component:** `services/hyrrapp-common` (`InternalHmacSigner`)
* **Evidence:** The current implementation uses symmetric HMAC-SHA256 with a pre-shared key shared across services.
* **Risk:** Compromise of one service's configuration file exposes the shared key to forge signatures for other services.
* **Recommended Correction:** Migrate to asymmetric public/private key pairs (RSA/ECDSA) or workload identity (SPIFFE/mTLS) where each service holds only its private key and verifies others via public keys.
* **Dependency:** Module 40+ (Production Security Hardening & Zero-Trust Mesh).
* **Acceptance Criteria:** Each service generates unique keypairs; receivers verify signatures using caller's public key retrieved from local truststore.
* **Responsible Module:** Module 40 (Production Hardening) / Module 45 (Security Certification).

---

### REM-11-02: Distributed Redis Nonce Cache for Horizontal Scale
* **Severity:** Low
* **Affected Component:** `services/hyrrapp-common` (`ReplayNonceGuard`)
* **Evidence:** `ReplayNonceGuard` maintains an in-memory `ConcurrentHashMap` with a sliding window.
* **Risk:** In multi-replica deployments (e.g. 5 instances of billing service), a replayed nonce sent to a different instance within the 5-minute skew window would not be caught by an in-memory instance-local guard.
* **Recommended Correction:** Back `ReplayNonceGuard` with Redis `SET key 1 EX 300 NX` when Redis is configured.
* **Dependency:** Module 12 (Redis Edge Rate Limiting) and Module 14 (Distributed State).
* **Acceptance Criteria:** Nonce validation checks a centralized Redis cluster with atomic set-if-not-exists and automatic TTL expiration.
* **Responsible Module:** Module 14 (Distributed Cache and State Management).

---

### REM-11-03: Kafka Broker SASL-SCRAM Authentication
* **Severity:** Medium
* **Affected Component:** Kafka Producers & Consumers across services
* **Evidence:** Current messaging runs in PLAINTEXT mode for local development.
* **Risk:** Unauthenticated brokers cannot verify producer workload identities on event ingestion.
* **Recommended Correction:** Configure SASL-SCRAM-512 authentication and per-topic ACLs on Kafka brokers in staging and production.
* **Dependency:** Module 20 (Kafka Platform & Event Infrastructure).
* **Acceptance Criteria:** Every service connects with its unique SASL user credentials and can only produce/consume permitted topics.
* **Responsible Module:** Module 20 (Event-Driven Architecture & Kafka Infrastructure).
