# HirrApp — Module 06 Deliverable 11: Verification & Production Acceptance Plan

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 06 — Recruitment Microservices Architecture & Migration Strategy
- **Deliverable:** Deliverable 11 — Verification & Production Acceptance Plan
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Role:** QA Architect, Performance & Chaos Test Lead
- **Status:** APPROVED / CANONICAL ACCEPTANCE SPECIFICATION

### Executive Overview
This document specifies the objective, testable verification protocol required to validate microservices boundaries, independent builds, container startup, event delivery, fault resilience, and rollback procedures. 

In accordance with strict QA standards, **compilation success is NOT equated with production readiness**. Every capability must pass automated integration, contract, and chaos tests before receiving production sign-off.

---

## 2. Production Acceptance Criteria by Architectural Dimension

### 2.1 Dimension 1: Service Boundary & Dependency Verification
- **Assertion:** Extracted service modules must not import internal packages of peer services.
- **Verification Tool:** ArchUnit automated architecture test suite:
  ```java
  @ArchTest
  public static final ArchRule no_cross_service_dependencies = 
      noClasses().that().resideInAPackage("..notification..")
                 .should().dependOnClassesThat().resideInAPackage("..application..");
  ```
- **Acceptance Criterion:** 100% pass on ArchUnit architecture test suite during `mvn test`.

### 2.2 Dimension 2: Independent Build Verification
- **Assertion:** Extracted service packages into a runnable fat JAR from its own module root.
- **Verification Command:** `.\mvnw.cmd clean package -pl service-notification-worker -am -DskipTests`.
- **Acceptance Criterion:** Build completes with `BUILD SUCCESS` generating `service-notification-worker.jar`; zero compilation dependencies on unrelated service source trees.

### 2.3 Dimension 3: Independent Startup & Health Check
- **Assertion:** Extracted service container starts up without requiring peer services to be online.
- **Verification Command:** `docker run -d --name test-notification -p 8081:8080 -e DB_URL=... hyrrapp-notifications:latest`.
- **Acceptance Criterion:** `curl -f http://localhost:8081/actuator/health` returns HTTP 200 `{"status":"UP"}` within 15 seconds.

### 2.4 Dimension 4: API Contract Compatibility Verification
- **Assertion:** Modifying backend service contracts does not break frontend clients.
- **Verification Tool:** Spring Cloud Contract / OpenAPI 3.0 diff validation in CI/CD pipeline.
- **Acceptance Criterion:** Breaking contract changes (removed fields, altered types) trigger automated build failure.

### 2.5 Dimension 5: Database Ownership & Row-Level Segregation
- **Assertion:** Dedicated service database user cannot query tables outside its authorized schema.
- **Verification Command:** Execute SQL as `hyrrapp_offers_user`: `SELECT * FROM users;`.
- **Acceptance Criterion:** PostgreSQL engine returns error `ERROR: permission denied for table users`.

### 2.6 Dimension 6: Distributed Workflow & Outbox Event Delivery
- **Assertion:** Triggering candidate stage transition writes event to `outbox_events`; background worker consumes and dispatches notification.
- **Verification Test:** `TransactionalOutboxIntegrationTest.testEventPublishedAndConsumed()`.
- **Acceptance Criterion:** Event row transitions from `PENDING` to `PUBLISHED` in under 2,000ms; duplicate redeliveries are acknowledged without duplicate email dispatch.

### 2.7 Dimension 7: Resilience4j Circuit Breaker & Chaos Recovery
- **Assertion:** Simulating an outage of the external calendar service does NOT crash candidate interview booking.
- **Verification Tool:** Chaos Mesh / Toxiproxy injecting 100% network drop on Google Calendar API.
- **Acceptance Criterion:** Circuit breaker trips to `OPEN` within 50 requests; candidate interview persists locally; outbox records retry job.

### 2.8 Dimension 8: Automated Rollback Verification
- **Assertion:** Deploying updated service version and triggering instant rollback leaves database records and legacy client requests completely intact.
- **Verification Protocol:** Deploy `v2` container, execute 100 requests, trigger automated container rollback to `v1`.
- **Acceptance Criterion:** Zero 5xx errors during rollback window; zero corrupt database rows detected by reconciliation script.

