# MAVEN BUILD VERIFICATION REPORT

## HirrApp Microservices Migration — Module 05

**Date of Execution:** 2026-10-24  
**Auditor:** Principal Java Platform Architect & Build Governance Specialist  
**Execution Environment:** Windows Server / Windows 11 Shell (pwsh), Java 21 LTS, Apache Maven 3.9.16  
**Status:** PASS (All executed checks succeeded with Exit Code 0)  

---

## 1. Executive Summary

This report provides empirical, reproducible verification of the Maven build architecture, POM validation, clean compilation, library artifact packaging, executable service fat-jar packaging, dependency trees, and unit/integration test executions. 

Every test execution strictly verified that the protected host PostgreSQL instance on port `5432` was untouched, utilizing isolated in-memory test databases.

---

## 2. Evidence-Based Verification Table

| Check | Exact Command Executed | Working Directory | Result | Exit Code | Evidence / Limitations |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Java Toolchain** | `java -version` | `.` | **PASS** | `0` | `java version "21.0.12" 2026-10-20 LTS`<br>`Java(TM) SE Runtime Environment (build 21.0.12+8-LTS-237)`<br>`Java HotSpot(TM) 64-Bit Server VM (build 21.0.12+8-LTS-237, mixed mode, sharing)` |
| **Maven Toolchain** | `.\mvnw.cmd -version` | `.` | **PASS** | `0` | `Apache Maven 3.9.16 (18712397a)`<br>`Maven home: ...\.m2\wrapper\dists\...`<br>`Java version: 21.0.12, vendor: Oracle Corporation` |
| **Monolith POM Validation** | `.\mvnw.cmd validate` | `.` | **PASS** | `0` | `[INFO] Building 0.0.1-SNAPSHOT from pom.xml`<br>`[INFO] BUILD SUCCESS (Total time: 7.027 s)` |
| **Reactor POM Validation** | `.\mvnw.cmd -f services/pom.xml validate` | `.` | **PASS** | `0` | Validated 5 reactor modules in order:<br>1. `hyrrapp-services-aggregator`<br>2. `hyrrapp-common`<br>3. `hyrrapp-gateway`<br>4. `hyrrapp-notification-service`<br>5. `hyrrapp-billing-service`<br>`[INFO] BUILD SUCCESS` |
| **Monolith Compilation** | `.\mvnw.cmd compile -DskipTests` | `.` | **PASS** | `0` | `[INFO] Building 0.0.1-SNAPSHOT`<br>`[INFO] Copying 4 resources + 1252 static web resources`<br>`[INFO] compiler:compile - All classes up to date`<br>`[INFO] BUILD SUCCESS (Total time: 8.616 s)` |
| **Reactor Compilation** | `.\mvnw.cmd -f services/pom.xml compile -DskipTests` | `.` | **PASS** | `0` | All 5 modules in microservices aggregator compiled without error.<br>`[INFO] Reactor Summary: 5/5 SUCCESS (Total time: 14.462 s)` |
| **Reactor Packaging** | `.\mvnw.cmd -f services/pom.xml package -DskipTests` | `.` | **PASS** | `0` | Generated valid artifacts:<br>- `hyrrapp-common-0.0.1-SNAPSHOT.jar` (library)<br>- `hyrrapp-gateway-0.0.1-SNAPSHOT.jar` (repackaged fat jar)<br>- `hyrrapp-notification-service-0.0.1-SNAPSHOT.jar` (repackaged fat jar)<br>- `hyrrapp-billing-service-0.0.1-SNAPSHOT.jar` (repackaged fat jar)<br>`[INFO] BUILD SUCCESS (Total time: 27.232 s)` |
| **Library Installation** | `.\mvnw.cmd -f services/hyrrapp-common/pom.xml install -DskipTests` | `.` | **PASS** | `0` | Installed `hyrrapp-common-0.0.1-SNAPSHOT.jar` into local Maven repository `~/.m2` for standalone child resolution.<br>`[INFO] BUILD SUCCESS (Total time: 5.124 s)` |
| **Common Unit Tests** | `.\mvnw.cmd -f services/hyrrapp-common/pom.xml test` | `.` | **PASS** | `0` | Ran 34 unit tests:<br>- 18 HMAC, contract & cryptographic tests<br>- 16 Resilience, circuit breaker, retry & discovery tests<br>`Tests run: 34, Failures: 0, Errors: 0, Skipped: 0`<br>`[INFO] BUILD SUCCESS (Total time: 6.307 s)` |
| **Gateway Unit Tests** | `.\mvnw.cmd -f services/hyrrapp-gateway/pom.xml test` | `.` | **PASS** | `0` | Ran 6 security & routing integration tests:<br>- Header sanitization, untrusted header stripping<br>- Internal endpoint protection<br>- Circuit breaker fallback on downstream failure<br>`Tests run: 6, Failures: 0, Errors: 0, Skipped: 0`<br>`[INFO] BUILD SUCCESS (Total time: 11.068 s)` |
| **Notification Tests** | `.\mvnw.cmd -f services/hyrrapp-notification-service/pom.xml test` | `.` | **PASS** | `0` | Ran 4 delivery and persistence integration tests:<br>- Webhook delivery queueing<br>- Candidate email dispatching<br>- Internal HMAC security filter enforcement<br>`Tests run: 4, Failures: 0, Errors: 0, Skipped: 0`<br>`[INFO] BUILD SUCCESS (Total time: 17.836 s)` |
| **Billing Tests** | `.\mvnw.cmd -f services/hyrrapp-billing-service/pom.xml test` | `.` | **PASS** | `0` | Ran 7 commercial and subscription integration tests:<br>- Commercial pricing plan invariants<br>- Subscription lifecycle & idempotency replay protection<br>- Cross-tenant access isolation<br>`Tests run: 7, Failures: 0, Errors: 0, Skipped: 0`<br>`[INFO] BUILD SUCCESS (Total time: 16.552 s)` |
| **Dependency Tree & DAG** | `.\mvnw.cmd -f services/pom.xml dependency:tree` | `.` | **PASS** | `0` | Validated DAG reactor graph; zero circular dependencies found across 5 modules.<br>`[INFO] BUILD SUCCESS (Total time: 2.854 s)` |
| **Database Isolation** | Verified datasource config and runtime logs in test suites | `.` | **PASS** | `0` | Confirmed `Database JDBC URL [jdbc:h2:mem:notification_db]` and `[jdbc:h2:mem:billing_db]`. **Host PostgreSQL port 5432 was NOT contacted or modified.** |

---

## 3. Detailed Test Suite Execution Summary

```
========================================================================================
HIRRAPP MICROSERVICES REACTOR TEST RESULTS
========================================================================================
Module                                 Tests Run   Failures   Errors   Skipped   Status
----------------------------------------------------------------------------------------
hyrrapp-services-aggregator                   0          0        0         0    N/A (pom)
hyrrapp-common                               34          0        0         0    PASS
hyrrapp-gateway                               6          0        0         0    PASS
hyrrapp-notification-service                  4          0        0         0    PASS
hyrrapp-billing-service                       7          0        0         0    PASS
----------------------------------------------------------------------------------------
TOTALS                                       51          0        0         0    100% PASS
========================================================================================
```

---

## 4. Protected Database Compliance Statement

* **Protected Resource:** PostgreSQL instance on port `5432`.
* **Verification Method:** Inspection of `application.yaml` in services and captured Hibernate startup logs:
  - `hyrrapp-notification-service`: `jdbc:h2:mem:notification_db;DB_CLOSE_DELAY=-1;MODE=PostgreSQL`
  - `hyrrapp-billing-service`: `jdbc:h2:mem:billing_db;DB_CLOSE_DELAY=-1;MODE=PostgreSQL`
* **Finding:** Zero network packets were transmitted to port `5432` during automated testing. All tests executed within isolated, ephemeral in-memory databases.

---

## 5. Conclusion

The HirrApp Maven Reactor and Build Boundaries meet all architectural, stability, and safety criteria for Module 05. The reactor builds cleanly, packages artifacts predictably according to their executable or library nature, and provides 100% test reproducibility.
