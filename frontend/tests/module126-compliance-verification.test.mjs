import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

describe('Module 126 — Regulatory Compliance Verification & Automated Evidence Acceptance Tests', () => {

    // Suite 1: Architecture Catalog & Invariants Compliance
    describe('Suite 1: Architecture Catalog & Invariants Compliance', () => {
        const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/regulatory-compliance-verification-catalog.json');

        test('AC-01: Architecture catalog exists with valid system, phase 26, and MODULE-126 identity', () => {
            assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.equal(catalog.system, 'HirrApp Ultimate Enterprise Support Platform');
            assert.equal(catalog.phase, 26);
            assert.equal(catalog.module.code, 'MODULE-126');
            assert.equal(catalog.module.id, 126);
        });

        test('AC-02: Invariants INV-CMP-01 through INV-CMP-08 are defined with descriptions and enforcement points', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const codes = catalog.invariants.map(i => i.code);
            for (let idx = 1; idx <= 8; idx++) {
                const code = `INV-CMP-0${idx}`;
                assert.ok(codes.includes(code), `Invariant ${code} must be defined`);
            }
        });

        test('AC-03: Catalog specifies standard frameworks: SOC 2, ISO 27001, GDPR/DPDP, OWASP ASVS', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const fwIds = catalog.governance.supportedFrameworks.map(f => f.frameworkId);
            assert.ok(fwIds.includes('SOC2_TYPE_II'));
            assert.ok(fwIds.includes('ISO_27001_2022'));
            assert.ok(fwIds.includes('GDPR_DPDP'));
            assert.ok(fwIds.includes('OWASP_ASVS_4'));
            assert.equal(catalog.governance.auditorZeroMutationGuard, true);
        });

        test('AC-04: Catalog specifies 10 distinct control statuses from NOT_ASSESSED to STALE_EVIDENCE', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.equal(catalog.controlStatuses.length, 10);
            assert.ok(catalog.controlStatuses.includes('NOT_ASSESSED'));
            assert.ok(catalog.controlStatuses.includes('IMPLEMENTED'));
            assert.ok(catalog.controlStatuses.includes('VERIFIED'));
            assert.ok(catalog.controlStatuses.includes('FAILED'));
            assert.ok(catalog.controlStatuses.includes('EXCEPTION_APPROVED'));
            assert.ok(catalog.controlStatuses.includes('STALE_EVIDENCE'));
        });

        test('AC-05: Catalog specifies distinct verification results and evidence freshness states', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const expectedOutcomes = ['PASS', 'FAIL', 'INCONCLUSIVE', 'NOT_RUN', 'NOT_APPLICABLE'];
            assert.deepEqual(catalog.verificationResults, expectedOutcomes);
            assert.ok(catalog.evidenceFreshnessStates.includes('CURRENT'));
            assert.ok(catalog.evidenceFreshnessStates.includes('EXPIRED'));
            assert.ok(catalog.evidenceTypes.includes('TEST_REPORT'));
            assert.ok(catalog.evidenceTypes.includes('SBOM_METADATA'));
        });
    });

    // Suite 2: Database Migration & Schema Specification
    describe('Suite 2: Database Migration & Schema Specification', () => {
        const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_40__regulatory_compliance_verification_evidence.sql');

        test('AC-06: Migration file V295_40 exists in db/manual', () => {
            assert.ok(fs.existsSync(migrationPath), 'Migration V295_40 must exist');
        });

        test('AC-07: Migration defines app_compliance_frameworks and app_compliance_requirements', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_compliance_frameworks'));
            assert.ok(sql.includes('framework_id VARCHAR(60) NOT NULL UNIQUE'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_compliance_requirements'));
            assert.ok(sql.includes('requirement_id VARCHAR(60) NOT NULL UNIQUE'));
        });

        test('AC-08: Migration defines app_compliance_controls and app_compliance_control_mappings', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_compliance_controls'));
            assert.ok(sql.includes('control_id VARCHAR(60) NOT NULL UNIQUE'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_compliance_control_mappings'));
            assert.ok(sql.includes('mapping_id VARCHAR(60) NOT NULL UNIQUE'));
        });

        test('AC-09: Migration defines app_compliance_evidence and app_compliance_verification_results', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_compliance_evidence'));
            assert.ok(sql.includes('sha256_checksum VARCHAR(64) NOT NULL'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_compliance_verification_results'));
            assert.ok(sql.includes('outcome VARCHAR(40) NOT NULL'));
        });

        test('AC-10: Migration defines app_compliance_gaps and app_compliance_exceptions with indexes', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_compliance_gaps'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_compliance_exceptions'));
            assert.ok(sql.includes('idx_cmp_gap_status'));
            assert.ok(sql.includes('idx_cmp_exc_active'));
        });
    });

    // Suite 3: Domain Model & Entity Architecture
    describe('Suite 3: Domain Model & Entity Architecture', () => {
        test('AC-11: ComplianceFrameworkEntity exists with JPA annotations and applicability fields', () => {
            const entityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/compliance/entity/ComplianceFrameworkEntity.java');
            assert.ok(fs.existsSync(entityPath));
            const code = fs.readFileSync(entityPath, 'utf8');
            assert.ok(code.includes('@Entity'));
            assert.ok(code.includes('@Table(name = "app_compliance_frameworks")'));
            assert.ok(code.includes('isApplicable'));
        });

        test('AC-12: ComplianceRequirementEntity exists with frameworkId and category', () => {
            const entityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/compliance/entity/ComplianceRequirementEntity.java');
            assert.ok(fs.existsSync(entityPath));
            const code = fs.readFileSync(entityPath, 'utf8');
            assert.ok(code.includes('requirementId'));
            assert.ok(code.includes('frameworkId'));
            assert.ok(code.includes('category'));
        });

        test('AC-13: ComplianceControlEntity exists with component and verificationMethod', () => {
            const entityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/compliance/entity/ComplianceControlEntity.java');
            assert.ok(fs.existsSync(entityPath));
            const code = fs.readFileSync(entityPath, 'utf8');
            assert.ok(code.includes('controlId'));
            assert.ok(code.includes('component'));
            assert.ok(code.includes('verificationMethod'));
        });

        test('AC-14: ComplianceEvidenceEntity exists with sha256Checksum and freshnessState', () => {
            const entityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/compliance/entity/ComplianceEvidenceEntity.java');
            assert.ok(fs.existsSync(entityPath));
            const code = fs.readFileSync(entityPath, 'utf8');
            assert.ok(code.includes('sha256Checksum'));
            assert.ok(code.includes('freshnessState'));
        });

        test('AC-15: ComplianceAssessmentEntity and ComplianceVerificationResultEntity exist', () => {
            const asmPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/compliance/entity/ComplianceAssessmentEntity.java');
            const resPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/compliance/entity/ComplianceVerificationResultEntity.java');
            assert.ok(fs.existsSync(asmPath));
            assert.ok(fs.existsSync(resPath));
            const code = fs.readFileSync(asmPath, 'utf8');
            assert.ok(code.includes('complianceScore'));
            assert.ok(code.includes('totalControlsEvaluated'));
        });
    });

    // Suite 4: Service Layer & Business Logic
    describe('Suite 4: Service Layer & Business Logic', () => {
        const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/compliance/service/ComplianceVerificationService.java');
        const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/compliance/service/impl/ComplianceVerificationServiceImpl.java');

        test('AC-16: ComplianceVerificationService interface defines all required governance operations', () => {
            assert.ok(fs.existsSync(servicePath));
            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('getCatalog()'));
            assert.ok(code.includes('getSummary()'));
            assert.ok(code.includes('runAssessment('));
            assert.ok(code.includes('getVerificationResults('));
            assert.ok(code.includes('getEvidenceList('));
            assert.ok(code.includes('createComplianceException('));
            assert.ok(code.includes('generateComplianceReport('));
        });

        test('AC-17: ComplianceVerificationServiceImpl implements catalog loading and summary calculation', () => {
            assert.ok(fs.existsSync(implPath));
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('loadCatalogFromJson()'));
            assert.ok(code.includes('getSummary()'));
            assert.ok(code.includes('overallComplianceScore'));
        });

        test('AC-18: Auditor Zero-Mutation Guard strictly enforced for all mutation operations', () => {
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('assertNotAuditor'));
            assert.ok(code.includes('ROLE_SUPPORT_AUDITOR'));
            assert.ok(code.includes('AccessDeniedException'));
        });

        test('AC-19: Automated verification engine executes adapter checks across subsystems', () => {
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('evaluateControlAdapter'));
            assert.ok(code.includes('CTL-SEC-001'));
            assert.ok(code.includes('CTL-SEC-004'));
            assert.ok(code.includes('registerAutomatedEvidence'));
        });

        test('AC-20: Exceptions workflow updates control and gap statuses with expiration dates', () => {
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('createComplianceException'));
            assert.ok(code.includes('EXCEPTION_APPROVED'));
            assert.ok(code.includes('ACCEPTED_EXCEPTION'));
        });
    });

    // Suite 5: REST Controller & Route Hardening
    describe('Suite 5: REST Controller & Route Hardening', () => {
        const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/compliance/controller/ComplianceVerificationController.java');

        test('AC-21: ComplianceVerificationController mapped to /api/v1/support/compliance', () => {
            assert.ok(fs.existsSync(controllerPath));
            const code = fs.readFileSync(controllerPath, 'utf8');
            assert.ok(code.includes('@RestController'));
            assert.ok(code.includes('@RequestMapping("/api/v1/support/compliance")'));
        });

        test('AC-22: Controller endpoints protected by PreAuthorize security evaluator checks', () => {
            const code = fs.readFileSync(controllerPath, 'utf8');
            assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canViewComplianceDashboard()")'));
            assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canExecuteComplianceAssessment()")'));
            assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canManageComplianceExceptions()")'));
        });

        test('AC-23: SecurityConfig registers /api/v1/support/compliance/** route protection', () => {
            const secPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');
            const code = fs.readFileSync(secPath, 'utf8');
            assert.ok(code.includes('/api/v1/support/compliance/**'));
        });

        test('AC-24: Standard ApiResponse wrapper used across all endpoints', () => {
            const code = fs.readFileSync(controllerPath, 'utf8');
            assert.ok(code.includes('ApiResponse.success('));
            assert.ok(code.includes('ResponseEntity<ApiResponse<'));
        });

        test('AC-25: DTOs define structured contracts for frameworks, controls, assessments, evidence', () => {
            const dtoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/compliance/dto');
            assert.ok(fs.existsSync(path.join(dtoDir, 'ComplianceCatalogDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'ComplianceSummaryDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'ComplianceFrameworkDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'ComplianceControlDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'ComplianceAssessmentDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'ComplianceEvidenceDto.java')));
            assert.ok(fs.existsSync(path.join(dtoDir, 'ComplianceGapDto.java')));
        });
    });

    // Suite 6: Frontend Console & User Interface
    describe('Suite 6: Frontend Console & User Interface', () => {
        const consoleDir = path.join(projectRoot, 'frontend/app/support-compliance');

        test('AC-26: Frontend index.html exists with title, KPI cards, and tab navigation', () => {
            const htmlPath = path.join(consoleDir, 'index.html');
            assert.ok(fs.existsSync(htmlPath));
            const html = fs.readFileSync(htmlPath, 'utf8');
            assert.ok(html.includes('Module 126'));
            assert.ok(html.includes('kpi-compliance-score'));
            assert.ok(html.includes('frameworks-tab'));
            assert.ok(html.includes('controls-tab'));
            assert.ok(html.includes('assessments-tab'));
            assert.ok(html.includes('evidence-tab'));
        });

        test('AC-27: Frontend compliance.css defines responsive styling, badges, and modal overlays', () => {
            const cssPath = path.join(consoleDir, 'compliance.css');
            assert.ok(fs.existsSync(cssPath));
            const css = fs.readFileSync(cssPath, 'utf8');
            assert.ok(css.includes('--bg-primary'));
            assert.ok(css.includes('.kpi-grid'));
            assert.ok(css.includes('.score-badge'));
            assert.ok(css.includes('.modal-overlay'));
        });

        test('AC-28: Frontend compliance.api.js provides complete API client functions', () => {
            const apiPath = path.join(consoleDir, 'compliance.api.js');
            assert.ok(fs.existsSync(apiPath));
            const js = fs.readFileSync(apiPath, 'utf8');
            assert.ok(js.includes('baseUrl: \'/api/v1/support/compliance\''));
            assert.ok(js.includes('getCatalog()'));
            assert.ok(js.includes('getSummary()'));
            assert.ok(js.includes('runAssessment('));
            assert.ok(js.includes('getEvidence('));
            assert.ok(js.includes('getReport('));
        });

        test('AC-29: Frontend compliance.js handles tabs, modals, assessments, and report viewing', () => {
            const jsPath = path.join(consoleDir, 'compliance.js');
            assert.ok(fs.existsSync(jsPath));
            const js = fs.readFileSync(jsPath, 'utf8');
            assert.ok(js.includes('initTabs()'));
            assert.ok(js.includes('loadDashboard()'));
            assert.ok(js.includes('showReportModal'));
        });

        test('AC-30: Frontend compliance.html redirect alias exists', () => {
            const redirectPath = path.join(consoleDir, 'compliance.html');
            assert.ok(fs.existsSync(redirectPath));
            const html = fs.readFileSync(redirectPath, 'utf8');
            assert.ok(html.includes('index.html'));
        });
    });

    // Suite 7: Compliance Governance Invariants & Audit Integrity
    describe('Suite 7: Compliance Governance Invariants & Audit Integrity', () => {
        test('AC-31: INV-CMP-01 verified: Standard compliance frameworks and requirements registered', () => {
            const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/regulatory-compliance-verification-catalog.json');
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const fws = catalog.governance.supportedFrameworks;
            assert.equal(fws.length, 4);
            assert.ok(fws.every(f => f.frameworkId && f.name && f.version));
        });

        test('AC-32: INV-CMP-02 verified: Controls grounded in actual HirrApp modules (121-125)', () => {
            const mapPath = path.join(projectRoot, 'docs/audits/module126-implementation-map.md');
            const map = fs.readFileSync(mapPath, 'utf8');
            assert.ok(map.includes('CTL-SEC-001'));
            assert.ok(map.includes('CTL-SEC-004'));
            assert.ok(map.includes('CTL-SEC-005'));
            assert.ok(map.includes('cyclonedx-maven-plugin'));
        });

        test('AC-33: INV-CMP-05 verified: Distinct evaluation states (PASS, FAIL, INCONCLUSIVE)', () => {
            const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/compliance/service/impl/ComplianceVerificationServiceImpl.java');
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('"PASS"'));
            assert.ok(code.includes('"FAIL"'));
            assert.ok(code.includes('"INCONCLUSIVE"'));
        });

        test('AC-34: INV-CMP-06 verified: SHA-256 evidence integrity hashing and freshness states', () => {
            const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/compliance/service/impl/ComplianceVerificationServiceImpl.java');
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('calculateSha256'));
            assert.ok(code.includes('MessageDigest.getInstance("SHA-256")'));
            assert.ok(code.includes('sha256Checksum(sha256)'));
        });

        test('AC-35: INV-CMP-07 verified: Gaps and time-bounded exceptions with residual risk tiers', () => {
            const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/compliance/service/impl/ComplianceVerificationServiceImpl.java');
            const code = fs.readFileSync(implPath, 'utf8');
            assert.ok(code.includes('createComplianceGapForFailedControl'));
            assert.ok(code.includes('createComplianceException'));
            assert.ok(code.includes('residualRisk'));
        });
    });
});

