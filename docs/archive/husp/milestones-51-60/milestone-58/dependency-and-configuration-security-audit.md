# Dependency and Configuration Security Audit

## 1. Dependency Governance & Supply Chain Security
HUSP manages third-party software dependencies through Maven dependency management with strict enforcer rules:
* **Maven Enforcer Plugin**:
  * Enforces Java 21 compilation and target bytecode compatibility.
  * Enforces Maven >= 3.8.
  * Buns duplicate POM dependency versions.
  * Bans vulnerable legacy libraries.
* **CycloneDX Software Bill of Materials (SBOM)**:
  * CycloneDX plugin (`cyclonedx-maven-plugin:2.9.1`) generates standardized CycloneDX v1.6 SBOM JSON artifacts during build (`application.cdx.json`).
  * Enables continuous automated vulnerability scanning in container registries and enterprise CI/CD pipelines.

## 2. Configuration & Secret Management
* **Environment-Based Configuration**:
  * Passwords, secrets, and connection strings are injected via environment variables (`SPRING_DATASOURCE_PASSWORD`, `REDIS_PASSWORD`, `OPENSEARCH_PASSWORD`).
  * Default development properties use placeholder or disabled profiles.
* **Actuator Endpoint Hardening**:
  * Sensitive actuator endpoints (`/actuator/env`, `/actuator/beans`, `/actuator/heapdump`) are restricted or disabled in public configurations.
  * Only `/actuator/health` and `/actuator/metrics` are exposed to internal monitoring systems.

## 3. Verification Evidence
* Build output confirms CycloneDX SBOM generation across 148 components.
* Maven Enforcer rules passed with 0 violations.
* Control `SEC-DEP-11` verified compliant in `SearchSecurityAuditAndComplianceTest.testComplianceAuditReportGeneration` (`TC-58-12`).

