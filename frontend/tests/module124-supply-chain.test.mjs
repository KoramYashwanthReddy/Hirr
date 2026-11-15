import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

describe('Module 124 — Software Supply-Chain Security & Dependency Vulnerability Management Acceptance Tests', () => {

    // Suite 1: Architecture Catalog & Invariants Compliance
    describe('Suite 1: Architecture Catalog & Invariants Compliance', () => {
        const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/software-supply-chain-dependency-vulnerability-catalog.json');

        test('AC-01: Architecture catalog exists with valid system, phase 25, and MODULE-124 identity', () => {
            assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.equal(catalog.system, 'HirrApp Ultimate Enterprise Support Platform');
            assert.equal(catalog.phase, 25);
            assert.equal(catalog.module.code, 'MODULE-124');
            assert.equal(catalog.module.id, 124);
        });

        test('AC-02: Invariants INV-SSC-01 through INV-SSC-08 are defined with descriptions and enforcement points', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const codes = catalog.invariants.map(i => i.code);
            for (let idx = 1; idx <= 8; idx++) {
                const code = `INV-SSC-0${idx}`;
                assert.ok(codes.includes(code), `Invariant ${code} must be defined`);
            }
        });

        test('AC-03: Multi-ecosystem specifications defined for Maven and npm', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const ecosystems = catalog.ecosystems.map(e => e.ecosystem);
            assert.ok(ecosystems.includes('MAVEN'));
            assert.ok(ecosystems.includes('NPM'));
        });

        test('AC-04: Vulnerability lifecycle states include all 9 standard triage states', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const expected = ['DETECTED', 'TRIAGED', 'CONFIRMED', 'REMEDIATION_IN_PROGRESS', 'MITIGATED', 'FIXED', 'ACCEPTED_EXCEPTION', 'FALSE_POSITIVE', 'REOPENED'];
            assert.deepEqual(catalog.vulnerabilityLifecycleStates, expected);
        });

        test('AC-05: Risk-based remediation SLA targets defined for all severity tiers', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.equal(catalog.remediationSlaDays.CRITICAL, 7);
            assert.equal(catalog.remediationSlaDays.HIGH, 30);
            assert.equal(catalog.remediationSlaDays.MEDIUM, 60);
            assert.equal(catalog.remediationSlaDays.LOW, 90);
        });
    });

    // Suite 2: Database Migration & Schema Specification
    describe('Suite 2: Database Migration & Schema Specification', () => {
        const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_38__software_supply_chain_dependency_vulnerability_security.sql');

        test('AC-06: Migration file V295_38 exists in db/manual', () => {
            assert.ok(fs.existsSync(migrationPath), 'Migration V295_38 must exist');
        });

        test('AC-07: Table app_dependency_inventory created with ecosystem, purl and checksum', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_dependency_inventory'));
            assert.ok(sql.includes('component_purl VARCHAR(255) NOT NULL UNIQUE'));
            assert.ok(sql.includes('ecosystem VARCHAR(40) NOT NULL'));
        });

        test('AC-08: Table app_dependency_vulnerabilities created with cvss_score and reachability', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_dependency_vulnerabilities'));
            assert.ok(sql.includes('vulnerability_id VARCHAR(80) NOT NULL UNIQUE'));
            assert.ok(sql.includes('reachability_assessment VARCHAR(255)'));
        });

        test('AC-09: Table app_vulnerability_exceptions created with approval and expiration tracking', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_vulnerability_exceptions'));
            assert.ok(sql.includes('exception_id VARCHAR(80) NOT NULL UNIQUE'));
            assert.ok(sql.includes('expires_at TIMESTAMP WITH TIME ZONE NOT NULL'));
        });

        test('AC-10: Tables app_sbom_metadata and app_supply_chain_audit_ledger created', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_sbom_metadata'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_supply_chain_audit_ledger'));
            assert.ok(sql.includes('payload_sha256 VARCHAR(64) NOT NULL'));
        });
    });

    // Suite 3: Backend Domain, Service & Controller Contracts
    describe('Suite 3: Backend Domain, Service & Controller Contracts', () => {
        test('AC-11: DependencyInventoryEntity and DependencyVulnerabilityEntity exist in entity package', () => {
            const invPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/supplychain/entity/DependencyInventoryEntity.java');
            const vulnPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/supplychain/entity/DependencyVulnerabilityEntity.java');
            assert.ok(fs.existsSync(invPath), 'DependencyInventoryEntity must exist');
            assert.ok(fs.existsSync(vulnPath), 'DependencyVulnerabilityEntity must exist');
        });

        test('AC-12: VulnerabilityExceptionEntity, SbomMetadataEntity, and SupplyChainAuditLedgerEntity exist', () => {
            const excPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/supplychain/entity/VulnerabilityExceptionEntity.java');
            const sbomPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/supplychain/entity/SbomMetadataEntity.java');
            const ledgerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/supplychain/entity/SupplyChainAuditLedgerEntity.java');
            assert.ok(fs.existsSync(excPath), 'VulnerabilityExceptionEntity must exist');
            assert.ok(fs.existsSync(sbomPath), 'SbomMetadataEntity must exist');
            assert.ok(fs.existsSync(ledgerPath), 'SupplyChainAuditLedgerEntity must exist');
        });

        test('AC-13: Repositories exist for all 5 supply chain entities', () => {
            const repoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/supplychain/repository');
            assert.ok(fs.existsSync(path.join(repoDir, 'DependencyInventoryRepository.java')));
            assert.ok(fs.existsSync(path.join(repoDir, 'DependencyVulnerabilityRepository.java')));
            assert.ok(fs.existsSync(path.join(repoDir, 'VulnerabilityExceptionRepository.java')));
            assert.ok(fs.existsSync(path.join(repoDir, 'SbomMetadataRepository.java')));
            assert.ok(fs.existsSync(path.join(repoDir, 'SupplyChainAuditLedgerRepository.java')));
        });

        test('AC-14: DTO classes defined in dto package', () => {
            const dtoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/supplychain/dto');
            assert.ok(fs.existsSync(path.join(dtoDir, 'SupplyChainCatalogDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'SupplyChainSummaryDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'DependencyItemDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'VulnerabilityFindingDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'TriageVulnerabilityRequest.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'CreateExceptionRequest.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'SbomSummaryDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'AutomatedScanResultDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'SupplyChainAuditDto.java')));
        });

        test('AC-15: SupplyChainSecurityService and SupplyChainSecurityServiceImpl implement business operations', () => {
            const svcPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/supplychain/service/SupplyChainSecurityService.java');
            const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/supplychain/service/impl/SupplyChainSecurityServiceImpl.java');
            assert.ok(fs.existsSync(svcPath), 'SupplyChainSecurityService interface must exist');
            assert.ok(fs.existsSync(implPath), 'SupplyChainSecurityServiceImpl must exist');

            const impl = fs.readFileSync(implPath, 'utf8');
            assert.ok(impl.includes('triageVulnerability('));
            assert.ok(impl.includes('registerException('));
            assert.ok(impl.includes('getSbomSummary('));
            assert.ok(impl.includes('runAutomatedScan('));
            assert.ok(impl.includes('recordSupplyChainAudit('));
        });

        test('AC-16: SupplyChainSecurityController exposes all 9 REST endpoints', () => {
            const ctrlPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/supplychain/controller/SupplyChainSecurityController.java');
            assert.ok(fs.existsSync(ctrlPath), 'SupplyChainSecurityController must exist');

            const ctrl = fs.readFileSync(ctrlPath, 'utf8');
            assert.ok(ctrl.includes('@GetMapping("/catalog")'));
            assert.ok(ctrl.includes('@GetMapping("/summary")'));
            assert.ok(ctrl.includes('@GetMapping("/dependencies")'));
            assert.ok(ctrl.includes('@GetMapping("/vulnerabilities")'));
            assert.ok(ctrl.includes('@PostMapping("/vulnerabilities/triage")'));
            assert.ok(ctrl.includes('@PostMapping("/exceptions")'));
            assert.ok(ctrl.includes('@GetMapping("/sbom")'));
            assert.ok(ctrl.includes('@PostMapping("/scan")'));
            assert.ok(ctrl.includes('@GetMapping("/audit-ledger")'));
        });
    });

    // Suite 4: Security Evaluator & Route Protection
    describe('Suite 4: Security Evaluator & Route Protection', () => {
        const evaluatorPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
        const securityConfigPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');

        test('AC-17: SupportSecurityEvaluator defines canViewSupplyChainDashboard methods', () => {
            const code = fs.readFileSync(evaluatorPath, 'utf8');
            assert.ok(code.includes('canViewSupplyChainDashboard(UserPrincipal principal)'));
            assert.ok(code.includes('canViewSupplyChainDashboard()'));
        });

        test('AC-18: SupportSecurityEvaluator defines canManageSupplyChainSecurity with Auditor Zero-Mutation Guard', () => {
            const code = fs.readFileSync(evaluatorPath, 'utf8');
            assert.ok(code.includes('canManageSupplyChainSecurity(UserPrincipal principal)'));
            assert.ok(code.includes('Auditor Zero-Mutation Guard: Auditor [{}] denied supply chain management'));
        });

        test('AC-19: SupportSecurityEvaluator defines canApproveVulnerabilityException with Auditor Zero-Mutation Guard', () => {
            const code = fs.readFileSync(evaluatorPath, 'utf8');
            assert.ok(code.includes('canApproveVulnerabilityException(UserPrincipal principal)'));
            assert.ok(code.includes('Auditor Zero-Mutation Guard: Auditor [{}] denied exception approval'));
        });

        test('AC-20: SecurityConfig secures /api/v1/support/supply-chain/** endpoint route', () => {
            const code = fs.readFileSync(securityConfigPath, 'utf8');
            assert.ok(code.includes('.requestMatchers("/api/v1/support/supply-chain/**").authenticated()'));
        });

        test('AC-21: Auditor Zero-Mutation Guard blocks ROLE_SUPPORT_AUDITOR mutations in service implementation', () => {
            const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/supplychain/service/impl/SupplyChainSecurityServiceImpl.java');
            const impl = fs.readFileSync(implPath, 'utf8');
            assert.ok(impl.includes('assertNotAuditor('));
            assert.ok(impl.includes('ROLE_SUPPORT_AUDITOR'));
            assert.ok(impl.includes('Auditor Zero-Mutation Guard: Read-only auditor role cannot perform supply chain mutations'));
        });
    });

    // Suite 5: Vulnerability Triage & Exception Governance Lifecycle
    describe('Suite 5: Vulnerability Triage & Exception Governance Lifecycle', () => {
        const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/supplychain/service/impl/SupplyChainSecurityServiceImpl.java');
        const impl = fs.readFileSync(implPath, 'utf8');

        test('AC-22: triageVulnerability updates status and saves reachability assessment', () => {
            assert.ok(impl.includes('vuln.setStatus(request.getNewStatus().toUpperCase())'));
            assert.ok(impl.includes('vuln.setReachabilityAssessment(request.getReachabilityAssessment())'));
        });

        test('AC-23: registerException creates time-bounded exception and transitions status to ACCEPTED_EXCEPTION', () => {
            assert.ok(impl.includes('vuln.setStatus("ACCEPTED_EXCEPTION")'));
            assert.ok(impl.includes('vulnerabilityExceptionRepository.save(exception)'));
            assert.ok(impl.includes('expiresAt(expiresAt)'));
        });

        test('AC-24: Only administrators can approve exceptions; non-admins are rejected', () => {
            assert.ok(impl.includes('assertCanApproveException('));
            assert.ok(impl.includes('Administrative role required to approve vulnerability exceptions'));
        });

        test('AC-25: Summary metrics penalty computation exempts actively excepted findings', () => {
            assert.ok(impl.includes('exceptedVulnIds.contains('));
            assert.ok(impl.includes('unexceptedCritical * 25'));
        });

        test('AC-26: Automated scan fails when unexcepted CRITICAL or HIGH vulnerabilities are detected', () => {
            assert.ok(impl.includes('boolean isPassing = (criticalCount == 0 && highCount == 0)'));
            assert.ok(impl.includes('Supply-chain security scan FAILED'));
        });
    });

    // Suite 6: CycloneDX SBOM Verification & Build Integrity
    describe('Suite 6: CycloneDX SBOM Verification & Build Integrity', () => {
        test('AC-27: CycloneDX maven plugin configured in pom.xml with spec 1.6 and JSON format', () => {
            const pomPath = path.join(projectRoot, 'pom.xml');
            const pom = fs.readFileSync(pomPath, 'utf8');
            assert.ok(pom.includes('cyclonedx-maven-plugin'));
            assert.ok(pom.includes('<schemaVersion>1.6</schemaVersion>'));
            assert.ok(pom.includes('<includeBomSerialNumber>true</includeBomSerialNumber>'));
        });

        test('AC-28: Generated CycloneDX SBOM exists with valid specVersion 1.6', () => {
            const sbomPath = path.join(projectRoot, 'target/classes/META-INF/sbom/application.cdx.json');
            assert.ok(fs.existsSync(sbomPath), 'CycloneDX SBOM file must exist in target/classes');
            const sbom = JSON.parse(fs.readFileSync(sbomPath, 'utf8'));
            assert.equal(sbom.bomFormat, 'CycloneDX');
            assert.equal(sbom.specVersion, '1.6');
            assert.ok(sbom.components.length > 0, 'SBOM must contain resolved components');
        });

        test('AC-29: SBOM contains component entries with Package URL (PURL), hashes, and license metadata', () => {
            const sbomPath = path.join(projectRoot, 'target/classes/META-INF/sbom/application.cdx.json');
            const sbom = JSON.parse(fs.readFileSync(sbomPath, 'utf8'));
            const comp = sbom.components.find(c => c.name === 'spring-boot-starter-data-jpa');
            assert.ok(comp, 'spring-boot-starter-data-jpa must be in SBOM');
            assert.ok(comp.purl.startsWith('pkg:maven/org.springframework.boot/spring-boot-starter-data-jpa'), 'PURL must be defined');
            assert.ok(comp.hashes.length > 0, 'Hashes must be present');
        });

        test('AC-30: Dockerfile enforces non-root container runtime (USER 10001:10001)', () => {
            const dockerPath = path.join(projectRoot, 'Dockerfile');
            assert.ok(fs.existsSync(dockerPath), 'Dockerfile must exist');
            const docker = fs.readFileSync(dockerPath, 'utf8');
            assert.ok(docker.includes('USER 10001:10001'));
            assert.ok(docker.includes('addgroup -g 10001'));
        });

        test('AC-31: CI/CD workflow ci-cd.yml defines multi-stage security and secret hygiene checks', () => {
            const ciPath = path.join(projectRoot, '.github/workflows/ci-cd.yml');
            assert.ok(fs.existsSync(ciPath), 'ci-cd.yml must exist');
            const ci = fs.readFileSync(ciPath, 'utf8');
            assert.ok(ci.includes('scan_secrets.py'));
            assert.ok(ci.includes('Verify Image Security & Non-Root User'));
        });
    });

    // Suite 7: Cryptographic SHA-256 Audit Ledger & Frontend Console
    describe('Suite 7: Cryptographic SHA-256 Audit Ledger & Frontend Console', () => {
        test('AC-32: SHA-256 message digest calculated and recorded in audit ledger for all mutations', () => {
            const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/supplychain/service/impl/SupplyChainSecurityServiceImpl.java');
            const impl = fs.readFileSync(implPath, 'utf8');
            assert.ok(impl.includes('MessageDigest.getInstance("SHA-256")'));
            assert.ok(impl.includes('auditLedgerRepository.save(ledger)'));
        });

        test('AC-33: Frontend console UI in frontend/app/support-supply-chain/ contains KPI grid and modals', () => {
            const htmlPath = path.join(projectRoot, 'frontend/app/support-supply-chain/index.html');
            assert.ok(fs.existsSync(htmlPath), 'index.html must exist');
            const html = fs.readFileSync(htmlPath, 'utf8');
            assert.ok(html.includes('kpi-health-score'));
            assert.ok(html.includes('vulns-tab'));
            assert.ok(html.includes('deps-tab'));
            assert.ok(html.includes('sbom-tab'));
            assert.ok(html.includes('triage-modal'));
            assert.ok(html.includes('exception-modal'));
        });

        test('AC-34: Frontend API module supply-chain.api.js provides all client operations', () => {
            const apiPath = path.join(projectRoot, 'frontend/app/support-supply-chain/supply-chain.api.js');
            assert.ok(fs.existsSync(apiPath), 'supply-chain.api.js must exist');
            const api = fs.readFileSync(apiPath, 'utf8');
            assert.ok(api.includes('getCatalog()'));
            assert.ok(api.includes('getSummary()'));
            assert.ok(api.includes('getDependencies('));
            assert.ok(api.includes('getVulnerabilities('));
            assert.ok(api.includes('triageVulnerability('));
            assert.ok(api.includes('registerException('));
            assert.ok(api.includes('getSbom()'));
            assert.ok(api.includes('runScan()'));
            assert.ok(api.includes('getAuditLedger()'));
        });

        test('AC-35: Implementation map docs/audits/module124-implementation-map.md documents architecture', () => {
            const mapPath = path.join(projectRoot, 'docs/audits/module124-implementation-map.md');
            assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
            const content = fs.readFileSync(mapPath, 'utf8');
            assert.ok(content.includes('INV-SSC-01'));
            assert.ok(content.includes('INV-SSC-08'));
            assert.ok(content.includes('CycloneDX v1.6'));
            assert.ok(content.includes('Auditor Zero-Mutation Guard'));
        });
    });
});

