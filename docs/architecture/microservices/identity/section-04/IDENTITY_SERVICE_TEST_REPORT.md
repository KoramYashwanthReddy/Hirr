# MODULE 27 — TEST EXECUTION REPORT

**Module:** 27 — Identity Service Extraction
**Execution Date:** 2026-10-24
**OS:** Windows 11 (PowerShell / Maven Wrapper)
**JDK:** Java 21.0.12 LTS

---

## 1. Execution Log & Results Summary

| Target / Command | Exit Code | Tests Run | Failures | Errors | Result |
|:---|:---:|:---:|:---:|:---:|:---:|
| `.\mvnw.cmd test -f services/pom.xml -pl hyrrapp-identity-service` | 0 | 10 | 0 | 0 | **PASS** |
| `.\mvnw.cmd test -f services/pom.xml -pl hyrrapp-gateway` | 0 | 67 | 0 | 0 | **PASS** |
| `.\mvnw.cmd test -f services/pom.xml -pl hyrrapp-common` | 0 | 81 | 0 | 0 | **PASS** |
| `.\mvnw.cmd test -f services/pom.xml -pl hyrrapp-notification-service` | 0 | 4 | 0 | 0 | **PASS** |
| `.\mvnw.cmd test -f services/pom.xml -pl hyrrapp-billing-service` | 0 | 7 | 0 | 0 | **PASS** |
| `.\mvnw.cmd test -f services/pom.xml` (Full Microservices Reactor) | 0 | 169 | 0 | 0 | **PASS** |
| `.\mvnw.cmd test "-Dtest=Module26RuntimeSecurityAuditTest,Module25ResilienceImplementationTest"` (Monolith) | 0 | 36 | 0 | 0 | **PASS** |

---

## 2. Port 5432 Isolation Proof

All tests were executed strictly against an isolated in-memory H2 database (`jdbc:h2:mem:identity_db;DB_CLOSE_DELAY=-1;MODE=PostgreSQL`).
Port 5432 was never opened, queried, migrated, or tested against during Module 27 execution.\n