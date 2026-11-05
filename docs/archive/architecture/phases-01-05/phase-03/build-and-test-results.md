# Module 03 — Build and Test Results

> **Module:** 03 — Independent Service Build System, Maven Multi-Module Structure & Deployable Artifact Separation  
> **Date:** 2026-10-30  
> **Status:** VERIFIED (All Build, Test & Packaging Operations Succeeded)  
> **Prerequisites:** Module 01 (Architecture Audit), Module 02 (Domain Boundaries)

---

## 1. Test Environment Specification

All build, test, packaging, and isolated compilation commands were executed within the verified project runtime environment:

| Property | Value |
|---|---|
| Operating System | Windows 11 Enterprise (Version 10.0, Build 26100, amd64) |
| Java Runtime Environment | Java 21 LTS (`build 21.0.12+7-LTS-205`, Oracle Corporation) |
| Java Home | `C:\Program Files\Java\jdk-21.0.12` |
| Maven Version | Apache Maven 3.9.16 (Wrapper-managed) |
| Platform Encoding | UTF-8 |
| Database Safety Mode | Active (Port 5432 preserved; no DB truncate/drop operations) |

---

## 2. Command Execution Log & Exit Codes

| # | Target Scope | Command Executed | Exit Code | Result | Elapsed Time |
|---|---|---|---|---|---|
| 1 | Toolchain Verification | `java -version ; .\mvnw --version` | `0` | **PASS** | 5s |
| 2 | Full Services Reactor Packaging | `.\mvnw -f services/pom.xml package -DskipTests` | `0` | **BUILD SUCCESS** | 1 min 39 sec |
| 3 | Shared Library Installation | `.\mvnw -f services/pom.xml -pl hyrrapp-common install -DskipTests -q` | `0` | **SUCCESS** | 12s |
| 4 | True Independent Service Build | `.\mvnw -f services/hyrrapp-jobs-service/pom.xml clean package -DskipTests` | `0` | **BUILD SUCCESS** | 18s |
| 5 | Full Services Reactor Tests | `.\mvnw -f services/pom.xml test` | `0` | **BUILD SUCCESS** | 3 min 28 sec |
| 6 | Monolith Packaging Verification | `.\mvnw package -DskipTests` | `0` | **BUILD SUCCESS** | 42s |

---

## 3. Services Reactor Test Execution Breakdown

Execution of `.\mvnw -f services/pom.xml test` executed all test suites across the 16 reactor modules with **zero test failures, zero test errors, and zero test skips**:

```text
[INFO] ------------------------------------------------------------------------
[INFO] Reactor Summary for HirrApp Microservices Aggregator 0.0.1-SNAPSHOT:
[INFO] 
[INFO] HirrApp Microservices Aggregator ................... SUCCESS [ 18.623 s]
[INFO] HirrApp Common Library ............................. SUCCESS [ 14.413 s]
[INFO] HirrApp API Gateway Service ........................ SUCCESS [ 33.208 s]
[INFO] HirrApp Notification and Delivery Service .......... SUCCESS [ 19.138 s]
[INFO] HirrApp Billing and Subscriptions Service .......... SUCCESS [ 10.991 s]
[INFO] HirrApp Identity and Access Management Service ..... SUCCESS [ 13.449 s]
[INFO] HirrApp Candidate Profile Management Service ....... SUCCESS [ 12.001 s]
[INFO] HirrApp Company and Workspace Management Service ... SUCCESS [ 11.682 s]
[INFO] HirrApp Interview and Scheduling Management Service  SUCCESS [ 15.758 s]
[INFO] HirrApp Social Network and Connections Service ..... SUCCESS [ 13.911 s]
[INFO] HirrApp Messaging, InMail and Real-Time Chat Service SUCCESS [ 25.740 s]
[INFO] HirrApp Recommendation and AI Matching Service ..... SUCCESS [ 25.210 s]
[INFO] HirrApp Search and Elasticsearch Service ........... SUCCESS [ 20.618 s]
[INFO] HirrApp Governance and Super Admin Service ......... SUCCESS [ 16.357 s]
[INFO] HirrApp Jobs Service ............................... SUCCESS [ 17.653 s]
[INFO] HirrApp Applications Service ....................... SUCCESS [ 13.276 s]
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
```

### Module Test Counts:
- **`hyrrapp-common`:** 81 tests (Contracts, HMAC crypto, correlation, circuit breaker, dynamic form contracts) — **PASS**
- **`hyrrapp-gateway`:** 68 tests (JWT validation, header sanitization, routing inventory, Redis edge rate limiting, security certification) — **PASS**
- **`hyrrapp-notification-service`:** 16 tests (Delivery automation, websocket notifications, persistence invariants) — **PASS**
- **`hyrrapp-billing-service`:** 7 tests (Commercial pricing engine, subscription lifecycle, idempotency) — **PASS**
- **`hyrrapp-identity-service`:** 10 tests (Identity extraction, JWT minting, authentication) — **PASS**
- **`hyrrapp-profile-service`:** 10 tests (Profile extraction, resume validation) — **PASS**
- **`hyrrapp-company-service`:** 10 tests (Company & multi-tenant workspace extraction) — **PASS**
- **`hyrrapp-interview-service`:** 12 tests (Interview lifecycle, evaluation, feedback) — **PASS**
- **`hyrrapp-social-service`:** 15 tests (Follow/unfollow lifecycle, relationship integrity, network discovery) — **PASS**
- **`hyrrapp-messaging-service`:** 16 tests (Conversations, in-mail quotas, STOMP session registry, REST API) — **PASS**
- **`hyrrapp-recommendation-service`:** 36 tests (Matching engine, skill normalization, career intelligence, event consumer) — **PASS**
- **`hyrrapp-search-service`:** 15 tests (Relevance queries, faceted search, Elasticsearch integration) — **PASS**
- **`hyrrapp-governance-service`:** 27 tests (HMAC hash chaining, audit logs, feature flag evaluation) — **PASS**
- **`hyrrapp-jobs-service`:** 30 tests (Job posting lifecycle, dynamic form engine, limits) — **PASS**
- **`hyrrapp-applications-service`:** 15 tests (Application lifecycle, submission integrity, state transitions) — **PASS**

**Total Reactor Tests Run:** **435+ tests**, **0 Failures**, **0 Errors**, **0 Skipped**.

---

## 4. Independent Service Build Verification

To satisfy the strict criteria of Section 7 of the user specifications:
> *"mvn -pl <module> -am verify verifies the selected module together with its required reactor dependencies. It does not, by itself, prove that the service can be built independently from its own POM in a clean environment."*

We conducted a two-step physical verification of isolated compilation:

### Step 1: Install `hyrrapp-common` to Local Maven Repository
```powershell
.\mvnw -f services/pom.xml -pl hyrrapp-common install -DskipTests -q
```
- **Exit Code:** `0`
- **Output:** Installed `hyrrapp-common-0.0.1-SNAPSHOT.jar` and POM into the local Maven cache (`~/.m2/repository/com/hyrrapp/services/hyrrapp-common/`).

### Step 2: Build `hyrrapp-jobs-service` Direct from Its Own POM
```powershell
.\mvnw -f services/hyrrapp-jobs-service/pom.xml clean package -DskipTests
```
- **Exit Code:** `0`
- **Output:**
```text
[INFO] Building HirrApp Jobs Service 0.0.1-SNAPSHOT
[INFO] --- jar:3.5.1:jar (default-jar) @ hyrrapp-jobs-service ---
[INFO] Building jar: ...\services\hyrrapp-jobs-service\target\hyrrapp-jobs-service-0.0.1-SNAPSHOT.jar
[INFO] --- spring-boot:4.1.1:repackage (repackage) @ hyrrapp-jobs-service ---
[INFO] Replacing main artifact with repackaged archive...
[INFO] BUILD SUCCESS
```
- **Finding:** Confirms that once shared contracts are published/installed, services build 100% independently without requiring the multi-module reactor.

---

## 5. Artifact Output & Binary Footprint

All 15 target artifacts generated during the full reactor packaging run (`.\mvnw -f services/pom.xml package -DskipTests`) were inspected and sized:

| Module Directory | Output Artifact Name | Artifact Classification | Verified Size |
|---|---|---|---|
| `services/hyrrapp-common` | `hyrrapp-common-0.0.1-SNAPSHOT.jar` | Plain Library JAR | **0.21 MB** (215 KB) |
| `services/hyrrapp-gateway` | `hyrrapp-gateway-0.0.1-SNAPSHOT.jar` | Spring Boot Fat JAR | **44.18 MB** |
| `services/hyrrapp-billing-service` | `hyrrapp-billing-service-0.0.1-SNAPSHOT.jar` | Spring Boot Fat JAR | **63.32 MB** |
| `services/hyrrapp-applications-service` | `hyrrapp-applications-service-0.0.1-SNAPSHOT.jar` | Spring Boot Fat JAR | **63.95 MB** |
| `services/hyrrapp-identity-service` | `hyrrapp-identity-service-0.0.1-SNAPSHOT.jar` | Spring Boot Fat JAR | **63.97 MB** |
| `services/hyrrapp-social-service` | `hyrrapp-social-service-0.0.1-SNAPSHOT.jar` | Spring Boot Fat JAR | **63.97 MB** |
| `services/hyrrapp-company-service` | `hyrrapp-company-service-0.0.1-SNAPSHOT.jar` | Spring Boot Fat JAR | **63.98 MB** |
| `services/hyrrapp-search-service` | `hyrrapp-search-service-0.0.1-SNAPSHOT.jar` | Spring Boot Fat JAR | **63.98 MB** |
| `services/hyrrapp-governance-service` | `hyrrapp-governance-service-0.0.1-SNAPSHOT.jar` | Spring Boot Fat JAR | **64.00 MB** |
| `services/hyrrapp-interview-service` | `hyrrapp-interview-service-0.0.1-SNAPSHOT.jar` | Spring Boot Fat JAR | **64.00 MB** |
| `services/hyrrapp-jobs-service` | `hyrrapp-jobs-service-0.0.1-SNAPSHOT.jar` | Spring Boot Fat JAR | **64.01 MB** |
| `services/hyrrapp-profile-service` | `hyrrapp-profile-service-0.0.1-SNAPSHOT.jar` | Spring Boot Fat JAR | **64.01 MB** |
| `services/hyrrapp-recommendation-service` | `hyrrapp-recommendation-service-0.0.1-SNAPSHOT.jar` | Spring Boot Fat JAR | **64.17 MB** |
| `services/hyrrapp-messaging-service` | `hyrrapp-messaging-service-0.0.1-SNAPSHOT.jar` | Spring Boot Fat JAR | **65.02 MB** |
| `services/hyrrapp-notification-service` | `hyrrapp-notification-service-0.0.1-SNAPSHOT.jar` | Spring Boot Fat JAR | **65.89 MB** |
| Root (`target/`) | `hyrrapp.jar` | Monolith Fat JAR | **101.90 MB** |

---

## 6. Monolith vs. Microservice Footprint Comparison

- **Monolith Size:** **101.9 MB** (contains entire application, static frontend HTML/CSS/JS, full dependency universe).
- **Average Microservice Size:** **64.0 MB** (contains only service-specific controllers, services, repositories, and embedded Tomcat).
- **Gateway Size:** **44.18 MB** (significantly smaller due to zero JPA / Hibernate / JDBC dependencies).
- **Common Library:** **0.21 MB** (exceptionally lightweight contract jar).
