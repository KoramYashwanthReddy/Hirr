# Module 124 — Software Supply-Chain Security & Dependency Vulnerability Management
## Implementation Map & Supply-Chain Governance Specification

**Project:** HirrApp Ultimate Enterprise Support System  
**Phase:** 25 — Enterprise Tenant Security, Advanced Isolation & Cross-Company Governance  
**Module:** 124 — Software Supply-Chain Security & Dependency Vulnerability Management  
**Catalog:** `src/main/resources/architecture/software-supply-chain-dependency-vulnerability-catalog.json`  

---

## 1. Executive Summary & Purpose

Module 124 establishes an enterprise software supply-chain security, automated vulnerability detection, continuous SBOM generation, and dependency change governance capability for HirrApp. Building upon Module 123 (Secrets Management & Configuration Security), Module 124 guarantees that both backend (Maven/Java 21) and frontend (npm/Node 20) third-party dependencies are continuously inventoried, evaluated against known vulnerability advisories, triaged with reachability analysis, verified for license compliance, and immutably audited using cryptographic SHA-256 event chaining.

---

## 2. Invariant Traceability & Enforcement Matrix

| Invariant Code | Invariant Name | Architectural Specification | Enforcement Point |
|---|---|---|---|
| `INV-SSC-01` | Authoritative Multi-Ecosystem Dependency Inventory | All direct and transitive components across backend (Maven) and frontend (npm) ecosystems are continuously inventoried with Package URLs (PURL), version numbers, dependency scopes, and cryptographic checksums. | `app_dependency_inventory`, `SupplyChainSecurityService.getDependencies()` |
| `INV-SSC-02` | Automated Continuous Vulnerability Detection | Dependencies are systematically scanned against trusted vulnerability databases (CVE, NVD, GitHub Advisory Database) on every build and scheduled cadence. | `SupplyChainSecurityService.runAutomatedScan()`, `npm audit`, CI/CD build gates |
| `INV-SSC-03` | Contextual Vulnerability Triage & Reachability Analysis | Vulnerability remediation is prioritized based on contextual risk, exploitability, reachability within HirrApp codebase, and exposure of sensitive credentials, rather than CVSS score alone. | `app_dependency_vulnerabilities` lifecycle states [DETECTED to FIXED], reachability justifications |
| `INV-SSC-04` | Safe Dependency Remediation & Convergence Integrity | Dependencies must never be blindly upgraded or downgraded. Transitive conflicts are resolved via centralized Maven dependencyManagement and lockfile synchronization while maintaining compatibility with Java 21 and Spring Boot. | Maven dependency convergence checks, regression tests prior to merge |
| `INV-SSC-05` | Standardized Software Bill of Materials (SBOM) Generation & Retention | Every release artifact is accompanied by a cryptographically verifiable CycloneDX v1.6 SBOM detailing components, licenses, cryptographic hashes, and dependency relationships. | `cyclonedx-maven-plugin:2.9.1`, `application.cdx.json`, `app_sbom_metadata` |
| `INV-SSC-06` | Build Input Verification & Hermetic Reproducibility | All build inputs (Maven wrapper distribution, official plugin coordinates, package registries, container base images) must originate from trusted sources and use pinned versions/hashes. | Maven wrapper configuration, npm strict lockfile (`package-lock.json`), non-root container user (`10001:10001`) |
| `INV-SSC-07` | CI/CD Security Gating & Least-Privilege Execution | The deployment pipeline fails fast if unmitigated CRITICAL or HIGH vulnerabilities exceed policy thresholds, while ensuring security scanners run under minimal permissions without exposure of production credentials. | `.github/workflows/ci-cd.yml` stage 1 security audit and quality gates |
| `INV-SSC-08` | Immutable Cryptographic Supply-Chain Audit & Exception Ledger | All vulnerability triage decisions, exception approvals, scan executions, and SBOM generation events are recorded in an append-only audit ledger secured with SHA-256 payload integrity hashing. | `app_supply_chain_audit_ledger` table with SHA-256 integrity digest computation |

---

## 3. Dependency Inventory & Vulnerability Triage Lifecycle

### 3.1 Lifecycle States
- `DETECTED`: Initial discovery by scanner.
- `TRIAGED`: Assessed by security engineer; reachability analyzed.
- `CONFIRMED`: Validated as impacting the application.
- `REMEDIATION_IN_PROGRESS`: Upgrade or patch branch in progress.
- `MITIGATED`: Compensating control or configuration mitigation active.
- `FIXED`: Remediated and verified in build.
- `ACCEPTED_EXCEPTION`: Formally approved exception with expiration date.
- `FALSE_POSITIVE`: Verified that vulnerable code path is absent or unreachable.
- `REOPENED`: Finding re-emerged in newer build or regression.

### 3.2 Risk-Based Remediation SLA Targets
- **CRITICAL**: 7 Days.
- **HIGH**: 30 Days.
- **MEDIUM**: 60 Days.
- **LOW**: 90 Days.

---

## 4. Software Bill of Materials (SBOM) Architecture

- **Standard**: CycloneDX v1.6 (JSON format).
- **Location in Artifact**: `META-INF/sbom/application.cdx.json`.
- **Attached Release Classifier**: `hyrrapp-0.0.1-SNAPSHOT-cyclonedx.json`.
- **Metadata Retained**:
  - PURL (`pkg:maven/group/artifact@version`, `pkg:npm/package@version`)
  - Cryptographic hashes: MD5, SHA-1, SHA-256, SHA-512
  - License expressions: SPDX IDs (`Apache-2.0`, `MIT`, `BSD-3-Clause`)
  - Dependency scopes: `compile`, `provided`, `runtime`, `test`

---

## 5. Database Schema Specification (Migration V295_38)

1. `app_dependency_inventory`: Catalog of all direct and transitive components.
2. `app_dependency_vulnerabilities`: Vulnerability findings, CVSS scores, reachability, and lifecycle states.
3. `app_vulnerability_exceptions`: Formal exception requests, risk justifications, and expiration dates.
4. `app_sbom_metadata`: SBOM generation records, component counts, and artifact SHA-256 digests.
5. `app_supply_chain_audit_ledger`: Append-only SHA-256 cryptographic audit ledger.

---

## 6. Access Control & Auditor Zero-Mutation Guard

- **View Supply Chain Dashboard & SBOM**:
  - Permitted: `ROLE_SUPER_ADMIN`, `ROLE_ADMIN`, `ROLE_SUPPORT_ADMIN`, `ROLE_SUPPORT_MANAGER`, `ROLE_SUPPORT_AUDITOR`, `ROLE_SUPPORT_QUALITY_AUDITOR`, `ROLE_SRE`, `ROLE_PLATFORM_ENGINEER`, `ROLE_DEVOPS_ENGINEER`, `ROLE_SECURITY_ENGINEER`.
- **Manage Vulnerabilities & Trigger Scans**:
  - Permitted: `ROLE_SUPER_ADMIN`, `ROLE_ADMIN`, `ROLE_SUPPORT_ADMIN`, `ROLE_SRE`, `ROLE_PLATFORM_ENGINEER`, `ROLE_SECURITY_ENGINEER`.
  - Blocked: `ROLE_SUPPORT_AUDITOR` (**Auditor Zero-Mutation Guard**).
- **Approve Vulnerability Exceptions**:
  - Permitted: `ROLE_SUPER_ADMIN`, `ROLE_ADMIN`.
  - Blocked: `ROLE_SUPPORT_AUDITOR` (**Auditor Zero-Mutation Guard**).

