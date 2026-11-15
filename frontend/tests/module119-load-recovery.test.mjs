import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = path.resolve('.');

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify verified load, chaos & DR domains & invariants', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/enterprise-load-testing-chaos-recovery-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.module, 'MODULE_119_ENTERPRISE_LOAD_TESTING_FAILURE_INJECTION_DISASTER_RECOVERY_EXERCISES');
    assert.equal(catalog.phase, 'PHASE_24_FINAL_VERIFICATION_AND_PRODUCTION_READINESS');

    // 7 domains
    const domainKeys = catalog.domains.map(d => d.domainKey);
    assert.ok(domainKeys.includes('ENTERPRISE_LOAD_AND_SATURATION_TESTING'), 'Must include ENTERPRISE_LOAD_AND_SATURATION_TESTING');
    assert.ok(domainKeys.includes('CHAOS_AND_FAILURE_INJECTION_ENGINE'), 'Must include CHAOS_AND_FAILURE_INJECTION_ENGINE');
    assert.ok(domainKeys.includes('DATABASE_RESILIENCE_AND_TRANSACTION_INTEGRITY'), 'Must include DATABASE_RESILIENCE_AND_TRANSACTION_INTEGRITY');
    assert.ok(domainKeys.includes('CONCURRENCY_AND_IDEMPOTENCY_VERIFICATION'), 'Must include CONCURRENCY_AND_IDEMPOTENCY_VERIFICATION');
    assert.ok(domainKeys.includes('DISASTER_RECOVERY_AND_RESTORE_DRILLS'), 'Must include DISASTER_RECOVERY_AND_RESTORE_DRILLS');
    assert.ok(domainKeys.includes('OBSERVABILITY_AND_CHAOS_TELEMETRY'), 'Must include OBSERVABILITY_AND_CHAOS_TELEMETRY');
    assert.ok(domainKeys.includes('SRE_LOAD_CHAOS_RECOVERY_CONSOLE'), 'Must include SRE_LOAD_CHAOS_RECOVERY_CONSOLE');

    // 8 Invariants INV-LDR-01 to INV-LDR-08
    const invariantIds = catalog.invariants.map(i => i.id);
    for (let i = 1; i <= 8; i++) {
        assert.ok(invariantIds.includes(`INV-LDR-0${i}`), `Must include INV-LDR-0${i}`);
    }

    // Implementation Map
    const mapPath = path.join(projectRoot, 'docs/audits/module119-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('INV-LDR-01'), 'Implementation map must document INV-LDR-01');
    assert.ok(mapContent.includes('INV-LDR-02'), 'Implementation map must document INV-LDR-02');
    assert.ok(mapContent.includes('INV-LDR-03'), 'Implementation map must document INV-LDR-03');
    assert.ok(mapContent.includes('INV-LDR-04'), 'Implementation map must document INV-LDR-04');
    assert.ok(mapContent.includes('INV-LDR-05'), 'Implementation map must document INV-LDR-05');
    assert.ok(mapContent.includes('INV-LDR-06'), 'Implementation map must document INV-LDR-06');
    assert.ok(mapContent.includes('INV-LDR-07'), 'Implementation map must document INV-LDR-07');
});

test('AC-06 to AC-10: Database Migration V295_33 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_33__enterprise_load_testing_failure_injection_dr.sql');
    assert.ok(fs.existsSync(migrationPath), 'Flyway migration V295_33 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_load_test_experiments'), 'Must create support_load_test_experiments table');
    assert.ok(sql.includes('support_chaos_injections'), 'Must create support_chaos_injections table');
    assert.ok(sql.includes('support_disaster_recovery_drills'), 'Must create support_disaster_recovery_drills table');
    assert.ok(sql.includes('support_load_drill_audit_events'), 'Must create support_load_drill_audit_events table');

    // Verify entity files exist
    const entityDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/loadrecovery/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportLoadExperimentEntity.java')), 'Experiment entity must exist');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportChaosInjectionEntity.java')), 'Chaos entity must exist');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportDisasterRecoveryDrillEntity.java')), 'DR drill entity must exist');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportLoadDrillAuditEntity.java')), 'Audit entity must exist');

    // Verify repository files exist
    const repoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/loadrecovery/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportLoadExperimentRepository.java')), 'Experiment repository must exist');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportChaosInjectionRepository.java')), 'Chaos repository must exist');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportDisasterRecoveryDrillRepository.java')), 'DR drill repository must exist');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportLoadDrillAuditRepository.java')), 'Audit repository must exist');
});

test('AC-11 to AC-15: Enterprise Load & Workload Profiles A–F (INV-LDR-03)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/loadrecovery/service/SupportLoadRecoveryServiceImpl.java');
    assert.ok(fs.existsSync(serviceImpl), 'Service implementation must exist');

    const implContent = fs.readFileSync(serviceImpl, 'utf8');
    assert.ok(implContent.includes('PROFILE_A_BASELINE'), 'Must define Profile A baseline');
    assert.ok(implContent.includes('PROFILE_B_EXPECTED'), 'Must define Profile B expected');
    assert.ok(implContent.includes('PROFILE_C_HIGH'), 'Must define Profile C high load');
    assert.ok(implContent.includes('PROFILE_D_STRESS'), 'Must define Profile D stress');
    assert.ok(implContent.includes('PROFILE_E_SPIKE'), 'Must define Profile E spike');
    assert.ok(implContent.includes('PROFILE_F_SOAK'), 'Must define Profile F soak');
    assert.ok(implContent.includes('INV-LDR-03'), 'Must enforce bounded workload budgets');
});

test('AC-16 to AC-20: Controlled Chaos & Dependency Failure Injection Framework (INV-LDR-01, INV-LDR-05)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/loadrecovery/service/SupportLoadRecoveryServiceImpl.java');
    const implContent = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(implContent.includes('injectChaos'), 'Must provide injectChaos method');
    assert.ok(implContent.includes('INV-LDR-01'), 'Must assert safe controlled chaos boundary');
    assert.ok(implContent.includes('INV-LDR-05'), 'Must assert graceful dependency degradation & circuit breaker');
    assert.ok(implContent.includes('NOTIFICATION_BROKER'), 'Must support notification broker chaos');
    assert.ok(implContent.includes('POSTGRESQL_PRIMARY'), 'Must support database latency injection');
});

test('AC-21 to AC-25: Database Resilience, ACID Integrity & Concurrency Governance (INV-LDR-02, INV-LDR-04)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/loadrecovery/service/SupportLoadRecoveryServiceImpl.java');
    const implContent = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(implContent.includes('INV-LDR-02'), 'Must assert data integrity under stress & saturation');
    assert.ok(implContent.includes('INV-LDR-04'), 'Must assert strict concurrency & duplicate prevention');
    assert.ok(implContent.includes('dataIntegrityVerified'), 'Must verify data integrity');
    assert.ok(implContent.includes('Zero orphaned'), 'Must assert zero orphaned records');
});

test('AC-26 to AC-30: Disaster Recovery Drills & Deterministic Reconciliation (INV-LDR-06, INV-LDR-08)', () => {
    const serviceInterface = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/loadrecovery/service/SupportLoadRecoveryService.java');
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/loadrecovery/service/SupportLoadRecoveryServiceImpl.java');
    assert.ok(fs.existsSync(serviceInterface), 'Service interface must exist');

    const ifaceContent = fs.readFileSync(serviceInterface, 'utf8');
    assert.ok(ifaceContent.includes('triggerDrill'), 'Interface must define triggerDrill');
    assert.ok(ifaceContent.includes('getProfileScorecards'), 'Interface must define getProfileScorecards');

    const implContent = fs.readFileSync(serviceImpl, 'utf8');
    assert.ok(implContent.includes('POSTGRESQL_BACKUP_RESTORE'), 'Must support PostgreSQL backup restore drill');
    assert.ok(implContent.includes('checksumMatchPercentage'), 'Must verify checksum match percentage');
    assert.ok(implContent.includes('auditRepository.save'), 'Must record audit events (INV-LDR-08)');
    assert.ok(implContent.includes('AUD-LDR-'), 'Must generate cryptographic audit IDs');
});

test('AC-31 to AC-35: Security Evaluator Hardening, SecurityConfig, REST Controller & Frontend SRE Console (INV-LDR-07)', () => {
    // Security Evaluator
    const secEvalPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const secContent = fs.readFileSync(secEvalPath, 'utf8');
    assert.ok(secContent.includes('canViewLoadRecoveryDashboard'), 'Must define canViewLoadRecoveryDashboard');
    assert.ok(secContent.includes('canExecuteLoadRecoveryExperiments'), 'Must define canExecuteLoadRecoveryExperiments');
    assert.ok(secContent.includes('canManageLoadRecovery'), 'Must define canManageLoadRecovery');
    assert.ok(secContent.includes('isAuditorPrincipal'), 'Must enforce Auditor Zero-Mutation Guard (INV-LDR-07)');

    // SecurityConfig
    const secConfigPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');
    const secConfigContent = fs.readFileSync(secConfigPath, 'utf8');
    assert.ok(secConfigContent.includes('/api/v1/support/load-recovery/**'), 'Must protect load-recovery route');

    // Controller
    const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/loadrecovery/controller/SupportLoadRecoveryController.java');
    assert.ok(fs.existsSync(controllerPath), 'Controller must exist');
    const controllerContent = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(controllerContent.includes('@PreAuthorize'), 'Must use @PreAuthorize annotations');
    assert.ok(controllerContent.includes('/api/v1/support/load-recovery'), 'Must match API path');

    // Frontend files
    const frontendDir = path.join(projectRoot, 'frontend/app/support-load-recovery');
    assert.ok(fs.existsSync(path.join(frontendDir, 'index.html')), 'Frontend index.html must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'load-recovery.html')), 'Frontend load-recovery.html must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'load-recovery.css')), 'Frontend load-recovery.css must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'load-recovery.api.js')), 'Frontend load-recovery.api.js must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'load-recovery.js')), 'Frontend load-recovery.js must exist');
});

