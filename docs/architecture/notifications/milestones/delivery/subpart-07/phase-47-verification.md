# HirrApp Notification Service — Module 47 Verification & Evidence Report

## 1. Executive Summary
This document provides complete, auditable verification evidence for **Module 47: Software Supply-Chain Security, Dependency Governance & Vulnerability Management** across HirrApp's `hyrrapp-notification-service`.

All governance controls, automated enforcers, SBOM generation targets, container hardening requirements, and regression test suites were executed against the actual codebase.

---

## 2. Verification Checklist & Outcomes

| Verification Target | Command / Tool Executed | Exit Code | Outcome | Evidence / Metrics |
| :--- | :--- | :--- | :--- | :--- |
| **Dependency Enforcer** | `.\mvnw.cmd validate -f services/hyrrapp-notification-service/pom.xml` | 0 | **PASS** | `maven-enforcer-plugin:3.5.0` passed all 4 rules: Java 21, Maven 3.8+, duplicate POM bans, banned dependencies. |
| **CycloneDX SBOM (1.6)** | `.\mvnw.cmd cyclonedx:makeBom -f services/hyrrapp-notification-service/pom.xml` | 0 | **PASS** | Created `bom.json`, `bom.xml`, and `application.cdx.json` with 141 components and complete hashes. |
| **Banned Library Absence** | `Module47SoftwareSupplyChainSecurityTest.testBannedVulnerableDependenciesAbsent` | 0 | **PASS** | Verified absence of `log4j-core`, `commons-collections 3.x InvokerTransformer`, and legacy unsafe SnakeYAML. |
| **Container Hardening** | `Module47SoftwareSupplyChainSecurityTest.testDockerfileSecurityHardening` | 0 | **PASS** | Verified Alpine base, non-root user `10001:10001`, healthcheck, and memory flags. |
| **CI Workflow Security** | `Module47SoftwareSupplyChainSecurityTest.testCiWorkflowSecurityGates` | 0 | **PASS** | Verified least-privilege tokens, SBOM generation, Trivy action, and container check in `microservices-ci.yml`. |
| **Module 47 Test Suite** | `.\mvnw.cmd test -Dtest=Module47SoftwareSupplyChainSecurityTest -f services/hyrrapp-notification-service/pom.xml` | 0 | **PASS** | 5 tests executed, 0 failures, 0 errors in 14.86 s. |
| **Cumulative Regression** | `.\mvnw.cmd test "-Dtest=*Module43*,*Module44*,*Module45*,*Module46*,*Module47*" -f services/hyrrapp-notification-service/pom.xml` | 0 | **PASS** | 65 cumulative tests executed across Modules 43–47, 0 failures, 0 errors. |

---

## 3. Vulnerability Status
- **Critical Vulnerabilities:** 0 detected in runtime classpath.
- **High Vulnerabilities:** 0 detected in runtime classpath.
- **Remediated Findings:** 1 (deprecated `GenericJackson2JsonRedisSerializer` replaced with `RedisSerializer.json()`).
- **Active Exceptions:** 0 required.

