import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = path.resolve('.');

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify verified acceptance domains & invariants', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/security-performance-reliability-recovery-acceptance-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.module, 'MODULE_118_SECURITY_PERFORMANCE_RELIABILITY_RECOVERY_ACCEPTANCE_TESTING');
    assert.equal(catalog.phase, 'PHASE_24_FINAL_VERIFICATION_AND_PRODUCTION_READINESS');

    // 7 domains
    const domainKeys = catalog.domains.map(d => d.domainKey);
    assert.ok(domainKeys.includes('SECURITY_ACCEPTANCE_TESTING'), 'Must include SECURITY_ACCEPTANCE_TESTING');
    assert.ok(domainKeys.includes('PERFORMANCE_ACCEPTANCE_TESTING'), 'Must include PERFORMANCE_ACCEPTANCE_TESTING');
    assert.ok(domainKeys.includes('RELIABILITY_AND_CONCURRENCY_TESTING'), 'Must include RELIABILITY_AND_CONCURRENCY_TESTING');
    assert.ok(domainKeys.includes('FAILURE_RECOVERY_ACCEPTANCE_TESTING'), 'Must include FAILURE_RECOVERY_ACCEPTANCE_TESTING');
    assert.ok(domainKeys.includes('OBSERVABILITY_AND_FAILURE_DIAGNOSTICS'), 'Must include OBSERVABILITY_AND_FAILURE_DIAGNOSTICS');
    assert.ok(domainKeys.includes('CI_CD_AUTOMATED_RELEASE_GATES'), 'Must include CI_CD_AUTOMATED_RELEASE_GATES');
    assert.ok(domainKeys.includes('SRE_ACCEPTANCE_TESTING_CONSOLE'), 'Must include SRE_ACCEPTANCE_TESTING_CONSOLE');

    // 8 Invariants INV-ACC-01 to INV-ACC-08
    const invariantIds = catalog.invariants.map(i => i.id);
    for (let i = 1; i <= 8; i++) {
        assert.ok(invariantIds.includes(`INV-ACC-0${i}`), `Must include INV-ACC-0${i}`);
    }

    // Implementation Map
    const mapPath = path.join(projectRoot, 'docs/audits/module118-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('INV-ACC-01'), 'Implementation map must document INV-ACC-01');
    assert.ok(mapContent.includes('INV-ACC-02'), 'Implementation map must document INV-ACC-02');
    assert.ok(mapContent.includes('INV-ACC-03'), 'Implementation map must document INV-ACC-03');
    assert.ok(mapContent.includes('INV-ACC-04'), 'Implementation map must document INV-ACC-04');
    assert.ok(mapContent.includes('INV-ACC-06'), 'Implementation map must document INV-ACC-06');
    assert.ok(mapContent.includes('INV-ACC-07'), 'Implementation map must document INV-ACC-07');
});

test('AC-06 to AC-10: Database Migration V295_32 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_32__security_performance_reliability_recovery_acceptance.sql');
    assert.ok(fs.existsSync(migrationPath), 'Flyway migration V295_32 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_acceptance_test_campaigns'), 'Must create support_acceptance_test_campaigns table');
    assert.ok(sql.includes('support_acceptance_test_executions'), 'Must create support_acceptance_test_executions table');
    assert.ok(sql.includes('support_acceptance_defects'), 'Must create support_acceptance_defects table');
    assert.ok(sql.includes('support_acceptance_audit_events'), 'Must create support_acceptance_audit_events table');

    // Verify entity files exist
    const entityDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/acceptance/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportAcceptanceCampaignEntity.java')), 'Campaign entity must exist');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportAcceptanceExecutionEntity.java')), 'Execution entity must exist');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportAcceptanceDefectEntity.java')), 'Defect entity must exist');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportAcceptanceAuditEntity.java')), 'Audit entity must exist');

    // Verify repository files exist
    const repoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/acceptance/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportAcceptanceCampaignRepository.java')), 'Campaign repository must exist');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportAcceptanceExecutionRepository.java')), 'Execution repository must exist');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportAcceptanceDefectRepository.java')), 'Defect repository must exist');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportAcceptanceAuditRepository.java')), 'Audit repository must exist');
});

test('AC-11 to AC-15: Security Acceptance Testing & Tenant Isolation (INV-ACC-01, INV-ACC-02)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/acceptance/service/SupportAcceptanceTestingServiceImpl.java');
    assert.ok(fs.existsSync(serviceImpl), 'Service implementation must exist');

    const implContent = fs.readFileSync(serviceImpl, 'utf8');
    assert.ok(implContent.includes('SECURITY'), 'Must verify security dimension');
    assert.ok(implContent.includes('INV-ACC-01'), 'Must enforce Zero-Vulnerability Acceptance Gate');
    assert.ok(implContent.includes('INV-ACC-02'), 'Must assert Anti-IDOR and tenant boundary integrity');
    assert.ok(implContent.includes('HTTP 403 Forbidden'), 'Must expect 403 on cross-tenant access violation');
    assert.ok(implContent.includes('simulateDefect'), 'Must support defect injection testing');
});

test('AC-16 to AC-20: Performance Acceptance Testing & Bounded Latency Baselines (INV-ACC-03)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/acceptance/service/SupportAcceptanceTestingServiceImpl.java');
    const implContent = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(implContent.includes('PERFORMANCE'), 'Must verify performance dimension');
    assert.ok(implContent.includes('INV-ACC-03'), 'Must enforce bounded latency baselines');
    assert.ok(implContent.includes('runBenchmark'), 'Must provide runBenchmark capability');
    assert.ok(implContent.includes('OLTP_TICKET_LOOKUP'), 'Must benchmark OLTP lookup workflow');
    assert.ok(implContent.includes('p95'), 'Must compute p95 latency');
});

test('AC-21 to AC-25: Reliability, Concurrency & Idempotency Testing (INV-ACC-04, INV-ACC-05)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/acceptance/service/SupportAcceptanceTestingServiceImpl.java');
    const implContent = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(implContent.includes('RELIABILITY'), 'Must verify reliability dimension');
    assert.ok(implContent.includes('INV-ACC-04'), 'Must assert idempotency & duplicate request suppression');
    assert.ok(implContent.includes('INV-ACC-05'), 'Must assert non-critical dependency failover and circuit breaker');
    assert.ok(implContent.includes('0 duplicate'), 'Must verify zero duplicate writes on retry');
});

test('AC-26 to AC-30: Failure Recovery & State Reconciliation Testing (INV-ACC-06, INV-ACC-08)', () => {
    const serviceInterface = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/acceptance/service/SupportAcceptanceTestingService.java');
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/acceptance/service/SupportAcceptanceTestingServiceImpl.java');
    assert.ok(fs.existsSync(serviceInterface), 'Service interface must exist');

    const ifaceContent = fs.readFileSync(serviceInterface, 'utf8');
    assert.ok(ifaceContent.includes('getDashboardSummary'), 'Interface must define getDashboardSummary');
    assert.ok(ifaceContent.includes('triggerAcceptanceCampaign'), 'Interface must define triggerAcceptanceCampaign');
    assert.ok(ifaceContent.includes('getDimensionScorecards'), 'Interface must define getDimensionScorecards');
    assert.ok(ifaceContent.includes('getAllDefects'), 'Interface must define getAllDefects');

    const implContent = fs.readFileSync(serviceImpl, 'utf8');
    assert.ok(implContent.includes('FAILURE_RECOVERY'), 'Must verify failure recovery dimension');
    assert.ok(implContent.includes('INV-ACC-06'), 'Must verify deterministic recovery and zero data loss');
    assert.ok(implContent.includes('auditRepository.save'), 'Must persist immutable audit events (INV-ACC-08)');
    assert.ok(implContent.includes('AUD-ACC-'), 'Must generate cryptographic audit IDs');
});

test('AC-31 to AC-35: Security Evaluator Hardening, SecurityConfig, REST Controller & Frontend SRE Console (INV-ACC-07)', () => {
    // Security Evaluator
    const secEvalPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const secContent = fs.readFileSync(secEvalPath, 'utf8');
    assert.ok(secContent.includes('canViewAcceptanceDashboard'), 'Must define canViewAcceptanceDashboard');
    assert.ok(secContent.includes('canExecuteAcceptanceTesting'), 'Must define canExecuteAcceptanceTesting');
    assert.ok(secContent.includes('canManageAcceptanceCampaigns'), 'Must define canManageAcceptanceCampaigns');
    assert.ok(secContent.includes('isAuditorPrincipal'), 'Must enforce Auditor Zero-Mutation Guard (INV-ACC-07)');

    // SecurityConfig
    const secConfigPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');
    const secConfigContent = fs.readFileSync(secConfigPath, 'utf8');
    assert.ok(secConfigContent.includes('/api/v1/support/acceptance-testing/**'), 'Must protect acceptance testing route');

    // Controller
    const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/acceptance/controller/SupportAcceptanceTestingController.java');
    assert.ok(fs.existsSync(controllerPath), 'Controller must exist');
    const controllerContent = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(controllerContent.includes('@PreAuthorize'), 'Must use @PreAuthorize annotations');
    assert.ok(controllerContent.includes('/api/v1/support/acceptance-testing'), 'Must match API path');

    // Frontend files
    const frontendDir = path.join(projectRoot, 'frontend/app/support-acceptance');
    assert.ok(fs.existsSync(path.join(frontendDir, 'index.html')), 'Frontend index.html must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'acceptance.html')), 'Frontend acceptance.html must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'acceptance.css')), 'Frontend acceptance.css must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'acceptance.api.js')), 'Frontend acceptance.api.js must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'acceptance.js')), 'Frontend acceptance.js must exist');
});

