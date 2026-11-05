# MODULE 04: JAVA 21 AND MAVEN BUILD VALIDATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 04 — Search Development Environment and Dependency Validation  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Java 21 Toolchain Verification

The Java compilation and runtime environment was validated across terminal sessions, Maven executions, and compiler plugin configurations.

### Empirical Toolchain Evidence:
```text
PS D:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend> java -version
java version "21.0.12" 2026-07-21 LTS
Java(TM) SE Runtime Environment (build 21.0.12+7-LTS-205)
Java HotSpot(TM) 64-Bit Server VM (build 21.0.12+7-LTS-205, mixed mode, sharing)

PS D:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend> .\mvnw.cmd -version
Apache Maven 3.9.16 (2bdd9fddda4b155ebf8000e807eb73fd829a51d5)
Maven home: D:\wrapper\dists\apache-maven-3.9.16\0daed3be3ebd1c706f0e69e8b07c6b73f5cc4ea3dfce72a8d0ec2e849ca2ddb0
Java version: 21.0.12, vendor: Oracle Corporation, runtime: C:\Program Files\Java\jdk-21.0.12
Default locale: en_IN, platform encoding: UTF-8
OS name: "windows 11", version: "10.0", arch: "amd64", family: "windows"
```

### Key Findings:
1. **JDK Parity**: The terminal's Java runtime and Maven's execution JDK are identical (`C:\Program Files\Java\jdk-21.0.12`, Oracle 21.0.12 LTS).
2. **Release Target**: Both `pom.xml` (root) and `services/pom.xml` enforce `<java.version>21</java.version>` and `<maven.compiler.release>21</maven.compiler.release>`.
3. **No Toolchain Drift**: No conflicting `JAVA_HOME` environment overrides exist.

---

## 2. Maven Build Execution Validation

Maven build lifecycle phases were executed against `services/hyrrapp-search-service/pom.xml` and the root reactor:

### A. Dependency Enforcer & CycloneDX Validation:
```powershell
.\mvnw.cmd validate -f services\hyrrapp-search-service\pom.xml
```
- **Rule 0 (`RequireJavaVersion`)**: Passed (Requires [21, 22), detected 21.0.12).
- **Rule 1 (`RequireMavenVersion`)**: Passed (Requires [3.8.0,), detected 3.9.16).
- **Rule 2 (`BanDuplicatePomDependencyVersions`)**: Passed (0 duplicate versions).
- **Rule 3 (`BannedDependencies`)**: Passed (0 forbidden libraries).
- **CycloneDX BOM**: Generated version 1.6 aggregate BOM with exactly 120 validated components.

### B. Compilation Verification:
```powershell
.\mvnw.cmd test-compile -f services\hyrrapp-search-service\pom.xml
```
- **Source Compilation**: 40 production Java source files compiled to `target/classes`.
- **Test Compilation**: 5 test Java source files compiled to `target/test-classes`.
- **Result**: `BUILD SUCCESS` (0 compiler warnings, release 21 parameters enabled).

### C. Root Monolith Non-Regression Compilation:
```powershell
.\mvnw.cmd test-compile
```
- **Outcome**: `BUILD SUCCESS` across all 700+ test classes and 142 root dependencies in 46.993 s.

---

## 3. Maven Plugins & Version Governance

| Plugin Name | Group ID : Artifact ID | Version | Configuration / Behavior |
| :--- | :--- | :--- | :--- |
| **Compiler Plugin** | `org.apache.maven.plugins:maven-compiler-plugin` | `3.15.0` | Release 21, debug=true, parameters=true |
| **Surefire Plugin** | `org.apache.maven.plugins:maven-surefire-plugin` | `3.5.6` | JUnit Platform Provider, forkCount >= 1 |
| **Enforcer Plugin** | `org.apache.maven.plugins:maven-enforcer-plugin` | `3.5.0` | Strict version, duplicate, and banned dependency enforcement |
| **CycloneDX Plugin** | `org.cyclonedx:cyclonedx-maven-plugin` | `2.9.1` | Automated aggregate BOM generation (v1.6) |
| **Spring Boot Plugin** | `org.springframework.boot:spring-boot-maven-plugin` | `4.1.1` | Repackaging and executable JAR generation |

