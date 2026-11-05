# DEPENDENCY AND SUPPLY-CHAIN SECURITY REPORT
## Software Bill of Materials (SBOM) and Dependency Audit Summary

**Project:** HirrApp Enterprise Talent Platform  
**Phase:** Phase E — Observability, Resilience & Runtime Security  
**Module:** 26 of 50  
**Status:** PASS  

---

## 1. Build & SBOM Generation

- **CycloneDX Plugin:** `cyclonedx-maven-plugin:2.9.1` automatically executes during build, generating CycloneDX v1.6 SBOM JSON (`application.cdx.json`) covering 135 components.
- **Key Framework Versions:**
  - OpenJDK 21 (LTS)
  - Spring Boot 3.5.0
  - Spring Security 6.x
  - JJWT 0.12.6
  - Resilience4j 2.2.0
  - Micrometer 1.14.x
- **Known Vulnerability Assessment:** All active dependencies resolve without critical CVEs impacting the runtime perimeter.
