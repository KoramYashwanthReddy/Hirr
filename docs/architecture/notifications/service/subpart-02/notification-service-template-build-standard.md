# HirrApp Microservices Template Build & Dependency Management Standard

## 1. Maven Reactor Topology & Multi-Module Architecture

HirrApp microservices operate within a multi-module Maven reactor coordinated by `services/pom.xml` (`com.hyrrapp.services:hyrrapp-services-aggregator:0.0.1-SNAPSHOT`).

### Build Hierarchy & Inheritance
- **Parent Reactor**: Inherits from `org.springframework.boot:spring-boot-starter-parent:4.1.1`.
- **Target Java Version**: Java 21 LTS (`<maven.compiler.release>21</maven.compiler.release>`).
- **Child Service Artifacts**: Microservices inherit from `hyrrapp-services-aggregator` via `<relativePath>../pom.xml</relativePath>`.
- **Template Artifacts**: Reusable templates live under `services/templates/microservice-template/` and reference `<relativePath>../../pom.xml</relativePath>`.

```mermaid
graph TD
    ParentReactor["services/pom.xml\n(hyrrapp-services-aggregator:4.1.1)"]
    CommonLib["services/hyrrapp-common\n(Standard JAR Library)"]
    GatewayService["services/hyrrapp-gateway\n(Executable Fat JAR)"]
    NotificationService["services/hyrrapp-notification-service\n(Executable Fat JAR)"]
    BillingService["services/hyrrapp-billing-service\n(Executable Fat JAR)"]
    MicroserviceTemplate["services/templates/microservice-template\n(Executable Fat JAR Template)"]
    LibraryTemplate["services/templates/library-template\n(Standard JAR Template)"]

    ParentReactor --> CommonLib
    ParentReactor --> GatewayService
    ParentReactor --> NotificationService
    ParentReactor --> BillingService
    ParentReactor --> MicroserviceTemplate
    ParentReactor --> LibraryTemplate

    CommonLib -.-> GatewayService
    CommonLib -.-> NotificationService
    CommonLib -.-> BillingService
    CommonLib -.-> MicroserviceTemplate
```

---

## 2. Dependency Convergence & Version Management

To prevent JAR hell, duplicate class definitions, and binary incompatibilities:
1. **Centralized Dependency Management**:
   The parent reactor controls all shared dependency versions via `<dependencyManagement>`:
   - `Lombok`: `1.18.36`
   - `JJWT` (JSON Web Token): `0.12.6` (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`)
   - `CycloneDX Maven Plugin`: `2.9.1` (Generates Software Bill of Materials SBOM in CycloneDX v1.6 format)
   - `Compiler Plugin`: `3.15.0`
   - `Surefire Plugin`: `3.5.6`
2. **Standard Microservice Dependencies**:
   - `com.hyrrapp.services:hyrrapp-common:0.0.1-SNAPSHOT`: Mandatory for canonical DTOs and W3C correlation.
   - `org.springframework.boot:spring-boot-starter-webmvc`: Web framework.
   - `org.springframework.boot:spring-boot-starter-validation`: Jakarta Bean Validation.
   - `org.springframework.boot:spring-boot-starter-actuator` & `spring-boot-health`: Health indicators and probes.
   - `io.micrometer:micrometer-registry-prometheus`: Metrics exporter.
   - `org.springframework.boot:spring-boot-starter-security`: Security filter chain.
3. **Packaging Isolation**:
   - Application services apply `spring-boot-maven-plugin` to package standalone executable archives with nested classes in `BOOT-INF/`.
   - Shared libraries omit `spring-boot-maven-plugin` to guarantee standard library distribution.

---

## 3. Independent Compilation & Packaging Validation

Any service provisioned via the Golden Path must be independently compilable and testable without relying on external reactor builds:

```bash
# Independent compilation and test run
./mvnw clean test -f services/hyrrapp-<domain>-service/pom.xml

# Independent packaging into standalone executable archive
./mvnw clean package -f services/hyrrapp-<domain>-service/pom.xml
```

The resulting Fat JAR is produced at `target/hyrrapp-<domain>-service-0.0.1-SNAPSHOT.jar` and can be launched immediately using `java -jar`.

