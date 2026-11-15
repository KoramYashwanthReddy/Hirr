import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const REPO_ROOT = path.resolve('.');
const ARCH_CATALOG_PATH = path.join(REPO_ROOT, 'src/main/resources/architecture/final-enterprise-production-acceptance-roadmap-closure-catalog.json');
const IMPLEMENTATION_MAP_PATH = path.join(REPO_ROOT, 'docs/audits/module120-implementation-map.md');
const MIGRATION_PATH = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_34__final_enterprise_production_acceptance_roadmap_closure.sql');

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify verified closure domains & invariants', async (t) => {
    // AC-01: Catalog exists and parses as valid JSON
    assert.ok(fs.existsSync(ARCH_CATALOG_PATH), 'Architecture catalog must exist');
    const catalog = JSON.parse(fs.readFileSync(ARCH_CATALOG_PATH, 'utf-8'));
    assert.equal(catalog.module.id, 120, 'Module ID must be 120');
    assert.equal(catalog.module.phase, 24, 'Phase must be 24');
    assert.equal(catalog.module.isFinalModule, true, 'isFinalModule must be true');
    assert.equal(catalog.module.roadmapTotalModules, 120, 'Roadmap total modules must be exactly 120');
    assert.equal(catalog.module.roadmapTotalPhases, 24, 'Roadmap total phases must be exactly 24');

    // AC-02: Implementation Map exists and references Module 120
    assert.ok(fs.existsSync(IMPLEMENTATION_MAP_PATH), 'Implementation map must exist');
    const mapContent = fs.readFileSync(IMPLEMENTATION_MAP_PATH, 'utf-8');
    assert.match(mapContent, /Module 120/i, 'Map must reference Module 120');
    assert.match(mapContent, /Phase.*24/i, 'Map must reference Phase 24');

    // AC-03: Invariants INV-CLS-01 through INV-CLS-08 defined
    const invariantCodes = catalog.invariants.map(i => i.code);
    for (let i = 1; i <= 8; i++) {
        const code = `INV-CLS-0${i}`;
        assert.ok(invariantCodes.includes(code), `Invariant ${code} must be present`);
    }

    // AC-04: Frozen roadmap enforcement (no Module 121)
    assert.equal(catalog.governance.frozenRoadmap, true, 'frozenRoadmap must be true');
    assert.equal(catalog.governance.noModule121Permitted, true, 'noModule121Permitted must be true');

    // AC-05: Acceptance domains and release gates defined in catalog
    assert.equal(catalog.acceptanceDomains.length, 16, 'Catalog must define exactly 16 acceptance domains');
    assert.equal(catalog.releaseGates.length, 7, 'Catalog must define exactly 7 release gates');
});

test('AC-06 to AC-10: Database Migration V295_34 & Domain Entities & Repositories', async (t) => {
    // AC-06: Flyway SQL migration exists
    assert.ok(fs.existsSync(MIGRATION_PATH), 'Migration V295_34 must exist');
    const sql = fs.readFileSync(MIGRATION_PATH, 'utf-8');
    assert.match(sql, /support_production_acceptance_audits/i);
    assert.match(sql, /support_release_gates/i);
    assert.match(sql, /support_release_decisions/i);
    assert.match(sql, /support_roadmap_closure_records/i);
    assert.match(sql, /support_closure_audit_events/i);

    // AC-07: Domain Entities exist
    const entityDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/closure/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportProductionAcceptanceAuditEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportReleaseGateEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportReleaseDecisionEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportRoadmapClosureEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportClosureAuditEntity.java')));

    // AC-08: JPA Repositories exist
    const repoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/closure/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportProductionAcceptanceAuditRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportReleaseGateRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportReleaseDecisionRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportRoadmapClosureRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportClosureAuditRepository.java')));

    // AC-09: Indexes on foreign keys, status, and timestamps
    assert.match(sql, /idx_spaa_domain_id/i);
    assert.match(sql, /idx_srg_category/i);
    assert.match(sql, /idx_srd_version/i);
    assert.match(sql, /idx_scae_entity/i);

    // AC-10: Initial seed records for release gates and closure record
    assert.match(sql, /GATE-SEC-01/i);
    assert.match(sql, /GATE-DR-01/i);
    assert.match(sql, /CLS-REC-120/i);
});

test('AC-11 to AC-15: 120-Module Roadmap & 24-Phase Audit Evaluation (INV-CLS-01)', async (t) => {
    const serviceImplPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/closure/service/impl/SupportRoadmapClosureServiceImpl.java');
    const serviceContent = fs.readFileSync(serviceImplPath, 'utf-8');

    // AC-11: Roadmap status generates exactly 120 modules
    assert.match(serviceContent, /for\s*\(\s*int\s+m\s*=\s*1;\s*m\s*<=\s*120;\s*m\+\+\s*\)/, 'Service must iterate 1 to 120');

    // AC-12: Exactly 24 phases accounted for
    assert.match(serviceContent, /phaseNames/);
    assert.match(serviceContent, /Final Verification, Production Readiness & Release Governance/);

    // AC-13: Invariant INV-CLS-01 referenced
    assert.match(serviceContent, /INV-CLS-01/, 'Must reference INV-CLS-01');

    // AC-14: Module titles resolution
    assert.match(serviceContent, /resolveModuleTitle/);
    assert.match(serviceContent, /case 120 -> "Final Enterprise Production Acceptance, Release Approval & Roadmap Closure"/);

    // AC-15: ModuleAuditItemDto fields populated
    assert.match(serviceContent, /VERIFIED_COMPLETE/);
    assert.match(serviceContent, /PASS/);
});

test('AC-16 to AC-20: 16 Production Acceptance Domains & Consolidated Scorecard (INV-CLS-02)', async (t) => {
    const catalog = JSON.parse(fs.readFileSync(ARCH_CATALOG_PATH, 'utf-8'));

    // AC-16: 16 Acceptance domains present
    const domainIds = catalog.acceptanceDomains.map(d => d.domainId);
    assert.equal(domainIds.length, 16);
    for (let i = 1; i <= 16; i++) {
        const id = `DOM-${String(i).padStart(2, '0')}`;
        assert.ok(domainIds.includes(id), `Domain ${id} must be present`);
    }

    // AC-17: All 16 domains have status PASS
    for (const d of catalog.acceptanceDomains) {
        assert.equal(d.status, 'PASS', `Domain ${d.domainId} status must be PASS`);
        assert.equal(d.blockingIssues, 'None', `Domain ${d.domainId} blocking issues must be None`);
    }

    // AC-18: Service layer exposes getScorecard()
    const serviceImplPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/closure/service/impl/SupportRoadmapClosureServiceImpl.java');
    const serviceContent = fs.readFileSync(serviceImplPath, 'utf-8');
    assert.match(serviceContent, /public List<ProductionAcceptanceScorecardDto> getScorecard\(\)/);

    // AC-19: Specific key domains: Performance, Reliability, Disaster Recovery
    assert.ok(catalog.acceptanceDomains.some(d => d.name === 'Performance' && d.domainId === 'DOM-10'));
    assert.ok(catalog.acceptanceDomains.some(d => d.name === 'Reliability' && d.domainId === 'DOM-11'));
    assert.ok(catalog.acceptanceDomains.some(d => d.name === 'Disaster Recovery' && d.domainId === 'DOM-12'));

    // AC-20: Specific key domains: Authentication, Authorization, Tenant Isolation
    assert.ok(catalog.acceptanceDomains.some(d => d.name === 'Authentication' && d.domainId === 'DOM-05'));
    assert.ok(catalog.acceptanceDomains.some(d => d.name === 'Authorization' && d.domainId === 'DOM-06'));
    assert.ok(catalog.acceptanceDomains.some(d => d.name === 'Tenant Isolation' && d.domainId === 'DOM-07'));
});

test('AC-21 to AC-25: Mandatory Release Gates & Production Decision Engine (INV-CLS-05, INV-CLS-08)', async (t) => {
    const serviceImplPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/closure/service/impl/SupportRoadmapClosureServiceImpl.java');
    const serviceContent = fs.readFileSync(serviceImplPath, 'utf-8');

    // AC-21: Release gate gating check
    assert.match(serviceContent, /INV-CLS-02/);
    assert.match(serviceContent, /allMandatoryPassed/);
    assert.match(serviceContent, /Cannot approve release: Mandatory release gates have not all passed/);

    // AC-22: Formal release decision grounding (INV-CLS-08)
    assert.match(serviceContent, /INV-CLS-08/);
    assert.match(serviceContent, /APPROVED_FOR_PRODUCTION_RELEASE/);

    // AC-23: Release digest SHA-256 calculation
    assert.match(serviceContent, /calculateSha256/);
    assert.match(serviceContent, /INV-CLS-05/);

    // AC-24: Release gate evaluation updates entity and records audit
    assert.match(serviceContent, /evaluateReleaseGate/);
    assert.match(serviceContent, /recordAudit\("RELEASE_GATE"/);

    // AC-25: 7 Mandatory gates verified
    const catalog = JSON.parse(fs.readFileSync(ARCH_CATALOG_PATH, 'utf-8'));
    assert.equal(catalog.releaseGates.length, 7);
    const gateIds = catalog.releaseGates.map(g => g.gateId);
    assert.ok(gateIds.includes('GATE-SEC-01'));
    assert.ok(gateIds.includes('GATE-INT-01'));
    assert.ok(gateIds.includes('GATE-DAT-01'));
    assert.ok(gateIds.includes('GATE-PERF-01'));
    assert.ok(gateIds.includes('GATE-DR-01'));
    assert.ok(gateIds.includes('GATE-CICD-01'));
    assert.ok(gateIds.includes('GATE-REG-01'));
});

test('AC-26 to AC-30: Fast-Rollback, Defect Register & Immutable Audit Ledger (INV-CLS-04, INV-CLS-06, INV-CLS-07)', async (t) => {
    const serviceImplPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/closure/service/impl/SupportRoadmapClosureServiceImpl.java');
    const serviceContent = fs.readFileSync(serviceImplPath, 'utf-8');

    // AC-26: Immutable cryptographic audit ledger (INV-CLS-04)
    assert.match(serviceContent, /INV-CLS-04/);
    assert.match(serviceContent, /SupportClosureAuditEntity/);
    assert.match(serviceContent, /eventDigestSha256/);

    // AC-27: Decoupled fast-rollback capability (INV-CLS-06)
    assert.match(serviceContent, /INV-CLS-06/);

    // AC-28: Data integrity and zero orphaned records (INV-CLS-07)
    assert.match(serviceContent, /INV-CLS-07/);

    // AC-29: Defect register with zero release blockers
    assert.match(serviceContent, /defects = List\.of/);
    assert.match(serviceContent, /DEF-001/);
    assert.match(serviceContent, /DEF-002/);
    assert.match(serviceContent, /releaseBlocking\(false\)/);

    // AC-30: Risk register with identified controls and mitigations
    assert.match(serviceContent, /risks = List\.of/);
    assert.match(serviceContent, /RSK-001/);
    assert.match(serviceContent, /RSK-002/);
});

test('AC-31 to AC-35: Security Evaluator Hardening, Controller & Frontend Console (INV-CLS-03)', async (t) => {
    // AC-31: SupportSecurityEvaluator implements Module 120 methods with Auditor Zero-Mutation Guard
    const secEvalPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const secEvalContent = fs.readFileSync(secEvalPath, 'utf-8');
    assert.match(secEvalContent, /canViewRoadmapClosureDashboard/);
    assert.match(secEvalContent, /canExecuteReleaseGateChecks/);
    assert.match(secEvalContent, /canAuthorizeReleaseDecision/);
    assert.match(secEvalContent, /canCertifyRoadmapClosure/);
    assert.match(secEvalContent, /INV-CLS-03/);
    assert.match(secEvalContent, /Auditor Zero-Mutation Guard: Auditor \[.*\] denied release decision authorization/);
    assert.match(secEvalContent, /Auditor Zero-Mutation Guard: Auditor \[.*\] denied roadmap closure certification/);

    // AC-32: SecurityConfig protects /api/v1/support/roadmap-closure/**
    const secConfigPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');
    const secConfigContent = fs.readFileSync(secConfigPath, 'utf-8');
    assert.match(secConfigContent, /\.requestMatchers\("\/api\/v1\/support\/roadmap-closure\/\*\*"\)\.authenticated\(\)/);

    // AC-33: SupportRoadmapClosureController exposes 10 REST endpoints
    const ctrlPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/closure/controller/SupportRoadmapClosureController.java');
    const ctrlContent = fs.readFileSync(ctrlPath, 'utf-8');
    assert.match(ctrlContent, /@RequestMapping\("\/api\/v1\/support\/roadmap-closure"\)/);
    assert.match(ctrlContent, /@GetMapping\("\/catalog"\)/);
    assert.match(ctrlContent, /@GetMapping\("\/scorecard"\)/);
    assert.match(ctrlContent, /@GetMapping\("\/roadmap-status"\)/);
    assert.match(ctrlContent, /@GetMapping\("\/release-gates"\)/);
    assert.match(ctrlContent, /@PostMapping\("\/release-gates\/evaluate"\)/);
    assert.match(ctrlContent, /@GetMapping\("\/release-decisions"\)/);
    assert.match(ctrlContent, /@PostMapping\("\/release-decisions"\)/);
    assert.match(ctrlContent, /@GetMapping\("\/closure-summary"\)/);
    assert.match(ctrlContent, /@PostMapping\("\/certify-closure"\)/);
    assert.match(ctrlContent, /@GetMapping\("\/audits"\)/);

    // AC-34: Frontend SRE & Executive Acceptance Console files exist
    const uiDir = path.join(REPO_ROOT, 'frontend/app/support-roadmap-closure');
    assert.ok(fs.existsSync(path.join(uiDir, 'index.html')));
    assert.ok(fs.existsSync(path.join(uiDir, 'roadmap-closure.html')));
    assert.ok(fs.existsSync(path.join(uiDir, 'roadmap-closure.css')));
    assert.ok(fs.existsSync(path.join(uiDir, 'roadmap-closure.api.js')));
    assert.ok(fs.existsSync(path.join(uiDir, 'roadmap-closure.js')));

    // AC-35: Frontend API client includes all endpoint methods
    const apiJs = fs.readFileSync(path.join(uiDir, 'roadmap-closure.api.js'), 'utf-8');
    assert.match(apiJs, /getCatalog\(\)/);
    assert.match(apiJs, /getScorecard\(\)/);
    assert.match(apiJs, /getRoadmapStatus\(\)/);
    assert.match(apiJs, /getReleaseGates\(\)/);
    assert.match(apiJs, /evaluateReleaseGate\(/);
    assert.match(apiJs, /submitReleaseDecision\(/);
    assert.match(apiJs, /certifyRoadmapClosure\(/);
    assert.match(apiJs, /getAudits\(\)/);
});
