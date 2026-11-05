# Notification & Email Microservices Maven Build Architecture

**Document Reference:** `HIRR-NOTIF-MOD-03-MAVEN-ARCH`  
**Module Identifier:** `Module 03` (Fixed 50-Module Roadmap)  
**Target Ecosystem:** Microservices Aggregator Reactor, Service POMs & Shared Libraries  
**Author:** Principal Java Architect, Senior Spring Boot Microservices Specialist, Enterprise CI/CD Lead  
**Date:** October 31, 2026  
**Status:** APPROVED FOR MODULE 03  

---

## 1. Maven Project Taxonomy & Hierarchy

HirrApp establishes a clean, decoupled two-tier Maven build architecture that cleanly separates the monolithic kernel from the extracted autonomous microservices.

```
[root pom.xml] (com.hyrrapp:hyrrapp)
  └── Monolithic Spring Boot Application (Legacy Kernel)
  └── Direct dependency on Spring Boot Parent 4.1.1
  └── NOT an aggregator reactor (Contains zero <modules>)

[services/pom.xml] (com.hyrrapp.services:hyrrapp-services-aggregator)
  ├── Packaging: pom
  ├── Parent: spring-boot-starter-parent:4.1.1
  ├── Centralized PluginManagement (maven-compiler-plugin 3.15.0 release 21, Lombok, CycloneDX)
  ├── Centralized DependencyManagement (hyrrapp-common, jjwt-api 0.12.6, jjwt-jackson)
  └── Child Service Modules (15):
        ├── hyrrapp-common (Shared Library JAR)
        ├── hyrrapp-gateway (Edge Gateway Service JAR)
        ├── hyrrapp-notification-service (Autonomous Notification Microservice JAR)
        ├── hyrrapp-billing-service (Billing & Subscription Microservice JAR)
        ├── hyrrapp-identity-service (Identity & Auth Microservice JAR)
        ├── hyrrapp-profile-service (Candidate Profile Microservice JAR)
        ├── hyrrapp-company-service (Company Microservice JAR)
        ├── hyrrapp-interview-service (Interview Microservice JAR)
        ├── hyrrapp-jobs-service (Jobs Microservice JAR)
        ├── hyrrapp-applications-service (Applications Microservice JAR)
        ├── hyrrapp-messaging-service (Messaging Infrastructure Configuration JAR)
        ├── hyrrapp-recommendation-service (Recommendation Microservice JAR)
        ├── hyrrapp-search-service (Search Microservice JAR)
        ├── hyrrapp-social-service (Social Microservice JAR)
        └── hyrrapp-governance-service (Governance & Audit Microservice JAR)
```

---

## 2. Project Classification Matrix

| Project Name | Repository Directory | Maven Coordinates | Packaging | Role Classification | Application Entry Point |
| :--- | :--- | :--- | :---: | :--- | :--- |
| **`hyrrapp`** | `/` (Root) | `com.hyrrapp:hyrrapp:0.0.1-SNAPSHOT` | `jar` | **LEGACY APPLICATION COMPONENT** | `CareerTrackBackendApplication` |
| **`hyrrapp-services-aggregator`** | `services/` | `com.hyrrapp.services:hyrrapp-services-aggregator:0.0.1-SNAPSHOT` | `pom` | **PARENT POM & ROOT AGGREGATOR** | N/A |
| **`hyrrapp-common`** | `services/hyrrapp-common/` | `com.hyrrapp.services:hyrrapp-common:0.0.1-SNAPSHOT` | `jar` | **SHARED LIBRARY** | Reusable filters & DTOs |
| **`hyrrapp-notification-service`**| `services/hyrrapp-notification-service/`| `com.hyrrapp.services:hyrrapp-notification-service:0.0.1-SNAPSHOT` | `jar` | **DEPLOYABLE SERVICE** | `NotificationServiceApplication` |
| **`hyrrapp-gateway`** | `services/hyrrapp-gateway/` | `com.hyrrapp.services:hyrrapp-gateway:0.0.1-SNAPSHOT` | `jar` | **DEPLOYABLE SERVICE** | `GatewayServiceApplication` |
| **`hyrrapp-messaging-service`** | `services/hyrrapp-messaging-service/` | `com.hyrrapp.services:hyrrapp-messaging-service:0.0.1-SNAPSHOT` | `jar` | **SHARED LIBRARY / CONFIG** | Event broker bindings |
| **`hyrrapp-billing-service`** | `services/hyrrapp-billing-service/` | `com.hyrrapp.services:hyrrapp-billing-service:0.0.1-SNAPSHOT` | `jar` | **DEPLOYABLE SERVICE** | `BillingServiceApplication` |

---

## 3. Java 21 & Spring Boot 4.1.1 Configuration Standards

### 3.1 Centralized Compiler Management (services/pom.xml)
To ensure build reproducibility and eliminate configuration drift across services, the parent POM defines:
```xml
<properties>
    <java.version>21</java.version>
    <maven.compiler.release>21</maven.compiler.release>
    <lombok.version>1.18.36</lombok.version>
    <hyrrapp.version>0.0.1-SNAPSHOT</hyrrapp.version>
    <jjwt.version>0.12.6</jjwt.version>
</properties>

<pluginManagement>
    <plugins>
        <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-compiler-plugin</artifactId>
            <version>3.15.0</version>
            <configuration>
                <release>21</release>
                <annotationProcessorPaths>
                    <path>
                        <groupId>org.projectlombok</groupId>
                        <artifactId>lombok</artifactId>
                        <version>${lombok.version}</version>
                    </path>
                </annotationProcessorPaths>
            </configuration>
        </plugin>
        <plugin>
            <groupId>org.cyclonedx</groupId>
            <artifactId>cyclonedx-maven-plugin</artifactId>
            <version>2.9.1</version>
            <configuration>
                <projectType>application</projectType>
                <schemaVersion>1.6</schemaVersion>
                <includeBomSerialNumber>true</includeBomSerialNumber>
                <outputFormat>all</outputFormat>
                <outputName>bom</outputName>
            </configuration>
        </plugin>
    </plugins>
</pluginManagement>
```

### 3.2 Software Bill of Materials (SBOM) Supply-Chain Security
Every build of `hyrrapp-notification-service` automatically generates a CycloneDX v1.6 SBOM file at:
`target/classes/META-INF/sbom/application.cdx.json` and attaches it as an artifact (`-cyclonedx.json`). This satisfies enterprise software supply-chain standards (NIST SP 800-161 / EO 14028).

---

## 4. Independent Service Build Execution Patterns

### Pattern A: Autonomous Service Build (Target Pattern)
A developer or CI runner operating strictly inside the microservice directory builds only the service and resolves dependencies via relative parent lookup:
```bash
# Executed from repository root
.\mvnw.cmd package -f services/hyrrapp-notification-service/pom.xml -DskipTests
```
*Verification:* Compiles 143 source classes, copies resources, packages `hyrrapp-notification-service-0.0.1-SNAPSHOT.jar` (69.7 MB), and repackages nested dependencies into `BOOT-INF/lib`. Total execution time: ~9.1s.

### Pattern B: Service Reactor Target with Dependencies
Builds the selected module and its upstream dependencies (e.g. `hyrrapp-common`):
```bash
.\mvnw.cmd test -f services/pom.xml -pl hyrrapp-notification-service -am
```
*Verification:* Builds aggregator, compiles common library, and runs all 141 tests in notification service with 100% success.
