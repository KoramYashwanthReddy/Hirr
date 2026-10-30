# HirrApp Module 44: Independent Build Matrix

## 1. Build Architecture & Multi-Reactor Topology

HirrApp maintains two legitimate build reactors:
1. **Monolithic Core Reactor (`pom.xml`):** Produces `hyrrapp.jar` containing the full enterprise backend, dynamic forms, recruitment lifecycle, and static assets.
2. **Microservices Aggregator Reactor (`services/pom.xml`):** Produces standalone artifacts for decoupled and transitional microservices.

---

## 2. Independent Build Verification Matrix

| Service / Component Name | Build Reactor | Tested Build Command | Artifact Generated | Clean Build Pass? | Standalone Executable? | External Dependencies Required for Build | Build Verification Status |
|---|---|---|---|---|---|---|---|
| **HirrApp Core Monolith** | Root `pom.xml` | `mvn package -DskipTests` | `target/hyrrapp.jar` (95.8 MB) | **YES** | **YES (Fat JAR)** | JDK 21, Maven Central | **PASS** |
| **hyrrapp-common** | `services/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common package -DskipTests` | `target/hyrrapp-common-0.0.1-SNAPSHOT.jar` (1.4 MB) | **YES** | NO (Library) | None | **PASS** |
| **hyrrapp-applications-service** | `services/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-applications-service -am package -DskipTests` | `target/hyrrapp-applications-service-0.0.1-SNAPSHOT.jar` (48 MB) | **YES** | **YES (Fat JAR)** | `hyrrapp-common` | **PASS** |
| **hyrrapp-jobs-service** | `services/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-jobs-service -am package -DskipTests` | `target/hyrrapp-jobs-service-0.0.1-SNAPSHOT.jar` (49 MB) | **YES** | **YES (Fat JAR)** | `hyrrapp-common` | **PASS** |
| **hyrrapp-gateway** | `services/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-gateway -am package -DskipTests` | `target/hyrrapp-gateway-0.0.1-SNAPSHOT.jar` (38 MB) | **YES** | **YES (Fat JAR)** | `hyrrapp-common` | **PASS** |
| **hyrrapp-billing-service** | `services/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-billing-service -am package -DskipTests` | `target/hyrrapp-billing-service-0.0.1-SNAPSHOT.jar` (45 MB) | **YES** | **YES (Fat JAR)** | `hyrrapp-common` | **PASS** |
| **hyrrapp-notification-service** | `services/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-notification-service -am package -DskipTests` | `target/hyrrapp-notification-service-0.0.1-SNAPSHOT.jar` (42 MB) | **YES** | **YES (Fat JAR)** | `hyrrapp-common` | **PASS** |
| **hyrrapp-identity-service** | `services/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-identity-service -am package -DskipTests` | `target/hyrrapp-identity-service-0.0.1-SNAPSHOT.jar` | **YES** | **YES (Fat JAR)** | `hyrrapp-common` | **PASS** |
| **hyrrapp-interview-service** | `services/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-interview-service -am package -DskipTests` | `target/hyrrapp-interview-service-0.0.1-SNAPSHOT.jar` | **YES** | **YES (Fat JAR)** | `hyrrapp-common` | **PASS** |
| **hyrrapp-profile-service** | `services/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-profile-service -am package -DskipTests` | `target/hyrrapp-profile-service-0.0.1-SNAPSHOT.jar` | **YES** | **YES (Fat JAR)** | `hyrrapp-common` | **PASS** |
| **hyrrapp-company-service** | `services/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-company-service -am package -DskipTests` | `target/hyrrapp-company-service-0.0.1-SNAPSHOT.jar` | **YES** | **YES (Fat JAR)** | `hyrrapp-common` | **PASS** |
| **hyrrapp-governance-service** | `services/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-governance-service -am package -DskipTests` | `target/hyrrapp-governance-service-0.0.1-SNAPSHOT.jar` | **YES** | **YES (Fat JAR)** | `hyrrapp-common` | **PASS** |
| **hyrrapp-search-service** | `services/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-search-service -am package -DskipTests` | `target/hyrrapp-search-service-0.0.1-SNAPSHOT.jar` | **YES** | **YES (Fat JAR)** | `hyrrapp-common` | **PASS** |
| **hyrrapp-messaging-service** | `services/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-messaging-service -am package -DskipTests` | `target/hyrrapp-messaging-service-0.0.1-SNAPSHOT.jar` | **YES** | **YES (Fat JAR)** | `hyrrapp-common` | **PASS** |
| **hyrrapp-recommendation-service** | `services/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-recommendation-service -am package -DskipTests` | `target/hyrrapp-recommendation-service-0.0.1-SNAPSHOT.jar` | **YES** | **YES (Fat JAR)** | `hyrrapp-common` | **PASS** |
| **hyrrapp-social-service** | `services/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-social-service -am package -DskipTests` | `target/hyrrapp-social-service-0.0.1-SNAPSHOT.jar` | **YES** | **YES (Fat JAR)** | `hyrrapp-common` | **PASS** |

---

## 3. Build Independence Conclusions

1. **Standalone Module Buildability:** Every candidate service under `services/` compiles independently by declaring a direct dependency on `hyrrapp-common`. Maven resolves this dependency locally without requiring remote repository publishes.
2. **Spring Boot Repackaging:** The `spring-boot-maven-plugin` repackages each service JAR with an embedded Tomcat servlet container and dedicated main class (e.g. `com.hyrrapp.applications.ApplicationsServiceApplication`).
3. **No Root Monolith Build Coupling:** The `services/` reactor build never imports or requires compiling `src/main/java` of the root application.

