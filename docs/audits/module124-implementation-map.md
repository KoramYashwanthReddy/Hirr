# Module 124 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/software-supply-chain-dependency-vulnerability-catalog.json`
```json
{
  "system": "HirrApp Ultimate Enterprise Support Platform",
  "phase": 25,
  "module": {
    "id": 124,
    "code": "MODULE-124",
    "name": "Software Supply-Chain Security & Dependency Vulnerability Management",
    "canonicalTitle": "Software Supply-Chain Security & Dependency Vulnerability Management",
    "phase": 25,
    "phaseName": "Enterprise Tenant Security, Advanced Isolation & Cross-Company Governance",
    "status": "ACTIVE",
    "version": "1.0.0"
  },
  "governance": {
    "architecturePattern": "MODULAR_MONOLITH",
    "runtime": "Java 21 LTS / Spring Boot 3.x",
    "persistence": "PostgreSQL 16 with Flyway migrations",
    "supplyChainPattern": "Automated Multi-Ecosystem Vulnerability Detection & Continuous SBOM Governance",
    "sbomStandard": "CycloneDX v1.6 (JSON)",
    "auditorZeroMutationGuard": true
  },
  "invariants": [
    {
      "code": "INV-SSC-01",
      "name": "Authoritative Multi-Ecosystem Dependency Inventory",
      "description": "All direct and transitive components across backend (Maven) and frontend (npm) ecosystems are continuously inventoried with Package URLs (PURL), version numbers, dependency scopes, and cryptographic checksums.",
      "enforcement": "CycloneDX maven plugin aggregate BOM generation and npm lockfile analysis persist accurate inventory records."
    },
    {
      "code": "INV-SSC-02",
      "name": "Automated Continuous Vulnerability Detection",
      "description": "Dependencies are systematically scanned against trusted vulnerability databases (CVE, NVD, GitHub Advisory Database) on every build and scheduled cadence, producing machine-readable audit reports.",
      "enforcement": "SupplyChainSecurityService, npm audit, and automated CI/CD security check gates."
    },
    {
      "code": "INV-SSC-03",
      "name": "Contextual Vulnerability Triage & Reachability Analysis",
      "description": "Vulnerability remediation is prioritized based on contextual risk, exploitability, reachability within HirrApp codebase, and exposure of sensitive credentials, rather than CVSS score alone.",
      "enforcement": "Triage lifecycle states [DETECTED, TRIAGED, CONFIRMED, REMEDIATION_IN_PROGRESS, MITIGATED, FIXED, ACCEPTED_EXCEPTION, FALSE_POSITIVE, REOPENED] with reachability justifications."
    },
    {
      "code": "INV-SSC-04",
      "name": "Safe Dependency Remediation & Convergence Integrity",
      "description": "Dependencies must never be blindly upgraded or downgraded. Transitive conflicts are resolved via centralized Maven dependencyManagement and lockfile synchronization while maintaining compatibility with Java 21 and Spring Boot.",
      "enforcement": "Maven dependency convergence checks, regression test execution prior to merging updates."
    },
    {
      "code": "INV-SSC-05",
      "name": "Standardized Software Bill of Materials (SBOM) Generation & Retention",
      "description": "Every release artifact is accompanied by a cryptographically verifiable CycloneDX v1.6 SBOM detailing components, licenses, cryptographic hashes, and dependency relationships.",
      "enforcement": "cyclonedx-maven-plugin embedded in build lifecycle and validated via app_sbom_metadata."
    },
    {
      "code": "INV-SSC-06",
      "name": "Build Input Verification & Hermetic Reproducibility",
      "description": "All build inputs (Maven wrapper distribution, official plugin coordinates, package registries, container base images) must originate from trusted sources and use pinned versions/hashes to prevent poisoned pipeline attacks.",
      "enforcement": "Maven wrapper SHA-256 verification, npm strict lockfile enforcement (npm ci), and minimal non-root container base images."
    },
    {
      "code": "INV-SSC-07",
      "name": "CI/CD Security Gating & Least-Privilege Execution",
      "description": "The deployment pipeline fails fast if unmitigated CRITICAL or HIGH vulnerabilities exceed policy thresholds, while ensuring security scanners run under minimal permissions without exposure of production credentials.",
      "enforcement": "CI/CD workflow stages in .github/workflows/ci-cd.yml and automated quality gate assertions."
    },
    {
      "code": "INV-SSC-08",
      "name": "Immutable Cryptographic Supply-Chain Audit & Exception Ledger",
      "description": "All vulnerability triage decisions, exception approvals, scan executions, and SBOM generation events are recorded in an append-only audit ledger secured with SHA-256 payload integrity hashing.",
      "enforcement": "app_supply_chain_audit_ledger table with SHA-256 integrity digest computation on every mutation."
    }
  ],
  "ecosystems": [
    {
      "ecosystem": "MAVEN",
      "runtime": "Java 21",
      "manifest": "pom.xml",
      "scanner": "CycloneDX + Maven Dependency Analyzer"
    },
    {
      "ecosystem": "NPM",
      "runtime": "Node 20",
      "manifest": "frontend/package.json",
      "lockfile": "frontend/package-lock.json",
      "scanner": "npm audit"
    }
  ],
  "vulnerabilityLifecycleStates": [
    "DETECTED",
    "TRIAGED",
    "CONFIRMED",
    "REMEDIATION_IN_PROGRESS",
    "MITIGATED",
    "FIXED",
    "ACCEPTED_EXCEPTION",
    "FALSE_POSITIVE",
    "REOPENED"
  ],
  "remediationSlaDays": {
    "CRITICAL": 7,
    "HIGH": 30,
    "MEDIUM": 60,
    "LOW": 90
  },
  "licensePolicy": {
    "permitted": [
      "Apache-2.0",
      "MIT",
      "BSD-2-Clause",
      "BSD-3-Clause",
      "ISC",
      "EPL-2.0"
    ],
    "reviewRequired": [
      "LGPL-2.1",
      "LGPL-3.0",
      "MPL-2.0"
    ],
    "prohibited": [
      "GPL-2.0",
      "GPL-3.0",
      "AGPL-3.0",
      "SSPL-1.0"
    ]
  }
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_38__software_supply_chain_dependency_vulnerability_security.sql` (tables: app_dependency_inventory, app_dependency_vulnerabilities, app_vulnerability_exceptions, app_sbom_metadata, app_supply_chain_audit_ledger)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/common/supplychain/controller/SupplyChainSecurityController.java`
  - Endpoints: /api/v1/support/supply-chain/api/v1/support/supply-chain, /api/v1/support/supply-chain/catalog, /api/v1/support/supply-chain/summary, /api/v1/support/supply-chain/dependencies, /api/v1/support/supply-chain/vulnerabilities, /api/v1/support/supply-chain/vulnerabilities/triage, /api/v1/support/supply-chain/exceptions, /api/v1/support/supply-chain/sbom, /api/v1/support/supply-chain/scan, /api/v1/support/supply-chain/audit-ledger
  - Methods: getCatalog, getSummary, getDependencies, getVulnerabilities, triageVulnerability, registerException, getSbom, runScan, getAuditLedger
- `src/main/java/com/hyrrapp/common/supplychain/dto/AutomatedScanResultDto.java`
- `src/main/java/com/hyrrapp/common/supplychain/dto/CreateExceptionRequest.java`
- `src/main/java/com/hyrrapp/common/supplychain/dto/DependencyItemDto.java`
- `src/main/java/com/hyrrapp/common/supplychain/dto/SbomSummaryDto.java`
- `src/main/java/com/hyrrapp/common/supplychain/dto/SupplyChainAuditDto.java`
- `src/main/java/com/hyrrapp/common/supplychain/dto/SupplyChainCatalogDto.java`
- `src/main/java/com/hyrrapp/common/supplychain/dto/SupplyChainSummaryDto.java`
- `src/main/java/com/hyrrapp/common/supplychain/dto/TriageVulnerabilityRequest.java`
- `src/main/java/com/hyrrapp/common/supplychain/dto/VulnerabilityFindingDto.java`
- `src/main/java/com/hyrrapp/common/supplychain/entity/DependencyInventoryEntity.java`
  - Methods: onPrePersist, onPreUpdate
- `src/main/java/com/hyrrapp/common/supplychain/entity/DependencyVulnerabilityEntity.java`
  - Methods: onPrePersist, onPreUpdate
- `src/main/java/com/hyrrapp/common/supplychain/entity/SbomMetadataEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/common/supplychain/entity/SupplyChainAuditLedgerEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/common/supplychain/entity/VulnerabilityExceptionEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/common/supplychain/repository/DependencyInventoryRepository.java`
- `src/main/java/com/hyrrapp/common/supplychain/repository/DependencyVulnerabilityRepository.java`
- `src/main/java/com/hyrrapp/common/supplychain/repository/SbomMetadataRepository.java`
- `src/main/java/com/hyrrapp/common/supplychain/repository/SupplyChainAuditLedgerRepository.java`
- `src/main/java/com/hyrrapp/common/supplychain/repository/VulnerabilityExceptionRepository.java`
- `src/main/java/com/hyrrapp/common/supplychain/service/SupplyChainSecurityService.java`
- `src/main/java/com/hyrrapp/common/supplychain/service/impl/SupplyChainSecurityServiceImpl.java`
  - Methods: init, getCatalog, getSummary, getDependencies, getVulnerabilities, triageVulnerability, registerException, getSbomSummary, runAutomatedScan, getAuditLedger, recordSupplyChainAudit
- `src/main/java/com/hyrrapp/config/SecurityConfig.java`
  - Methods: securityFilterChain, authenticationManager, passwordEncoder, csrfTokenRepository, corsConfigurationSource
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
