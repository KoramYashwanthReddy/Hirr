# Notification & Microservices Maven Dependency Audit

**Document Reference:** `HIRR-NOTIF-MOD-03-DEP-AUDIT`  
**Module Identifier:** `Module 03` (Fixed 50-Module Roadmap)  
**Target Ecosystem:** Dependency Graph, Version Alignment, Coupling & FIX-22 Reconciliation  
**Author:** Software Supply-Chain Engineer & Senior Build Specialist  
**Date:** October 31, 2026  
**Status:** APPROVED FOR MODULE 03  

---

## 1. Internal Dependency Boundaries

Static analysis of Maven POM dependencies across the repository verified:
- **No Inward Monolith Dependency:** `services/hyrrapp-notification-service/pom.xml` does NOT declare `<groupId>com.hyrrapp</groupId><artifactId>hyrrapp</artifactId>`. It has zero dependencies on the monolithic application JAR.
- **Controlled Shared Library Usage:** The notification microservice depends exclusively on `com.hyrrapp.services:hyrrapp-common:0.0.1-SNAPSHOT`.
- **Shared Library Content:** `hyrrapp-common` contains generic cross-cutting concerns (e.g. `ApiErrorResponse`, `GlobalExceptionHandler`, `CorrelationIdFilter`, `JwtClaims`). It contains zero domain business logic, zero entities, and zero database repositories.

---

## 2. Investigation of Audit Finding FIX-22 (Maven Compiler Consolidation)

### 2.1 Audit Claim vs. Verified Repository State
- **Audit Claim (FIX-22):** "Possible Maven configuration duplication, inconsistent compiler targets, and uncertainty about independent service builds."
- **Repository Investigation:**
  1. We inspected all 15 child POMs under `services/*/pom.xml` for `maven-compiler-plugin` declarations.
  2. **Result: Exactly 0 child POMs override or duplicate `maven-compiler-plugin`!**
  3. Every service inherits the centralized configuration from `services/pom.xml`:
     - `<java.version>21</java.version>`
     - `<maven.compiler.release>21</maven.compiler.release>`
     - `<release>21</release>` under `maven-compiler-plugin:3.15.0`.
  4. Root monolith `pom.xml` also specifies `<java.version>21</java.version>`.
- **Verified Status:** **RESOLVED & CONSISTENT**. There is zero compiler target drift. All projects compile under Java 21 LTS release semantics.

---

## 3. Circular Dependency Verification

| Dependency Relationship | Direction | Verified State |
| :--- | :---: | :---: |
| `hyrrapp-notification-service` -> `hyrrapp-common` | Forward | Allowed (Shared Library) |
| `hyrrapp-common` -> `hyrrapp-notification-service` | Reverse | **NONE** (Zero dependency) |
| `hyrrapp-notification-service` -> `hyrrapp-gateway` | Cross-Service | **NONE** (Zero dependency) |
| `hyrrapp-notification-service` -> `hyrrapp` (Monolith) | Cross-Boundary | **NONE** (Zero dependency) |
| **Circular Dependency Result** | | **0 CIRCULAR DEPENDENCIES CONFIRMED** |

---

## 4. Software Supply-Chain & Dependency Version Governance

The microservices parent POM (`services/pom.xml`) pins all shared dependency versions via `<dependencyManagement>`:
- `spring-boot-dependencies`: `4.1.1`
- `lombok`: `1.18.36`
- `jjwt-api` / `jjwt-impl` / `jjwt-jackson`: `0.12.6`
- `cyclonedx-maven-plugin`: `2.9.1` (Spec version 1.6)
- `postgresql`: Managed by Spring Boot starter parent
- `h2`: Managed by Spring Boot starter parent (`<scope>runtime</scope>`)
