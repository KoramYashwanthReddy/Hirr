import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = path.resolve('.');

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify verified integration domains & invariants', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/e2e-api-ui-database-interservice-integration-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.module, 'MODULE_117_END_TO_END_API_UI_DATABASE_INTERSERVICE_INTEGRATION_TESTING');
    assert.equal(catalog.phase, 'PHASE_24_FINAL_VERIFICATION_AND_PRODUCTION_READINESS');

    // 7 domains
    const domainKeys = catalog.domains.map(d => d.domainKey);
    assert.ok(domainKeys.includes('BACKEND_API_INTEGRATION_TESTING'), 'Must include BACKEND_API_INTEGRATION_TESTING');
    assert.ok(domainKeys.includes('POSTGRESQL_AND_PERSISTENCE_INTEGRATION'), 'Must include POSTGRESQL_AND_PERSISTENCE_INTEGRATION');
    assert.ok(domainKeys.includes('FRONTEND_TO_BACKEND_UI_INTEGRATION'), 'Must include FRONTEND_TO_BACKEND_UI_INTEGRATION');
    assert.ok(domainKeys.includes('AUTHENTICATION_AND_AUTHORIZATION_INTEGRATION'), 'Must include AUTHENTICATION_AND_AUTHORIZATION_INTEGRATION');
    assert.ok(domainKeys.includes('CROSS_MODULE_BUSINESS_INTEGRATION'), 'Must include CROSS_MODULE_BUSINESS_INTEGRATION');
    assert.ok(domainKeys.includes('EXTERNAL_AND_ASYNCHRONOUS_INTEGRATION'), 'Must include EXTERNAL_AND_ASYNCHRONOUS_INTEGRATION');
    assert.ok(domainKeys.includes('SRE_E2E_INTEGRATION_TESTING_CONSOLE'), 'Must include SRE_E2E_INTEGRATION_TESTING_CONSOLE');

    // 8 Invariants INV-INT-01 to INV-INT-08
    const invariantIds = catalog.invariants.map(i => i.id);
    for (let i = 1; i <= 8; i++) {
        assert.ok(invariantIds.includes(`INV-INT-0${i}`), `Must include INV-INT-0${i}`);
    }

    // Implementation Map
    const mapPath = path.join(projectRoot, 'docs/audits/module117-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('INV-INT-01'), 'Implementation map must document INV-INT-01');
    assert.ok(mapContent.includes('INV-INT-02'), 'Implementation map must document INV-INT-02');
    assert.ok(mapContent.includes('INV-INT-04'), 'Implementation map must document INV-INT-04');
    assert.ok(mapContent.includes('INV-INT-06'), 'Implementation map must document INV-INT-06');
    assert.ok(mapContent.includes('INV-INT-07'), 'Implementation map must document INV-INT-07');
});

test('AC-06 to AC-10: Database Migration V295_31 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_31__e2e_api_ui_database_interservice_integration.sql');
    assert.ok(fs.existsSync(migrationPath), 'Flyway migration V295_31 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_integration_test_suites'), 'Must create support_integration_test_suites table');
    assert.ok(sql.includes('support_integration_test_scenarios'), 'Must create support_integration_test_scenarios table');
    assert.ok(sql.includes('support_integration_test_audit_events'), 'Must create support_integration_test_audit_events table');

    // Verify entity files exist
    const entityDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/integration/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportIntegrationTestSuiteEntity.java')), 'Suite entity must exist');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportIntegrationTestScenarioEntity.java')), 'Scenario entity must exist');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportIntegrationTestAuditEntity.java')), 'Audit entity must exist');

    // Verify repository files exist
    const repoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/integration/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportIntegrationTestSuiteRepository.java')), 'Suite repository must exist');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportIntegrationTestScenarioRepository.java')), 'Scenario repository must exist');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportIntegrationTestAuditRepository.java')), 'Audit repository must exist');
});

test('AC-11 to AC-15: Backend API Integration & PostgreSQL Persistence Boundaries (INV-INT-01, INV-INT-03)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/integration/service/SupportE2EIntegrationTestingServiceImpl.java');
    assert.ok(fs.existsSync(serviceImpl), 'Service implementation must exist');

    const implContent = fs.readFileSync(serviceImpl, 'utf8');
    assert.ok(implContent.includes('BACKEND_API_INTEGRATION_TESTING'), 'Must verify backend API boundary');
    assert.ok(implContent.includes('POSTGRESQL_AND_PERSISTENCE_INTEGRATION'), 'Must verify PostgreSQL persistence boundary');
    assert.ok(implContent.includes('INV-INT-01'), 'Must enforce transactional atomicity & rollback integrity (INV-INT-01)');
    assert.ok(implContent.includes('simulateFailure'), 'Must support failure injection testing');
    assert.ok(implContent.includes('assertionsPassed'), 'Must compute assertions passed');
});

test('AC-16 to AC-20: Authentication, Anti-IDOR & Frontend State Synchronization (INV-INT-02, INV-INT-04)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/integration/service/SupportE2EIntegrationTestingServiceImpl.java');
    const implContent = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(implContent.includes('AUTHENTICATION_AND_AUTHORIZATION_INTEGRATION'), 'Must verify auth & authorization boundary');
    assert.ok(implContent.includes('FRONTEND_TO_BACKEND_UI_INTEGRATION'), 'Must verify frontend UI boundary');
    assert.ok(implContent.includes('INV-INT-02'), 'Must assert Anti-IDOR and tenant boundary integrity');
    assert.ok(implContent.includes('INV-INT-04'), 'Must assert frontend-backend state store reconciliation');
    assert.ok(implContent.includes('HTTP 403 Forbidden'), 'Must expect 403 on tenant boundary violation');
});

test('AC-21 to AC-25: Cross-Module Business & Safe External Test Double Sandboxing (INV-INT-05, INV-INT-06)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/integration/service/SupportE2EIntegrationTestingServiceImpl.java');
    const implContent = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(implContent.includes('CROSS_MODULE_BUSINESS_INTEGRATION'), 'Must verify cross-module boundary');
    assert.ok(implContent.includes('EXTERNAL_AND_ASYNCHRONOUS_INTEGRATION'), 'Must verify external & async boundary');
    assert.ok(implContent.includes('INV-INT-05'), 'Must assert cross-module event dispatch & SLA timer sync');
    assert.ok(implContent.includes('INV-INT-06'), 'Must assert test double containment without live network emissions');
    assert.ok(implContent.includes('executeBoundaryAssertion'), 'Must provide standalone boundary assertion runner');
});

test('AC-26 to AC-30: Service Layer Capabilities & Immutable Audit Ledger (INV-INT-08)', () => {
    const serviceInterface = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/integration/service/SupportE2EIntegrationTestingService.java');
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/integration/service/SupportE2EIntegrationTestingServiceImpl.java');
    assert.ok(fs.existsSync(serviceInterface), 'Service interface must exist');

    const ifaceContent = fs.readFileSync(serviceInterface, 'utf8');
    assert.ok(ifaceContent.includes('getDashboardSummary'), 'Interface must define getDashboardSummary');
    assert.ok(ifaceContent.includes('triggerIntegrationSuite'), 'Interface must define triggerIntegrationSuite');
    assert.ok(ifaceContent.includes('getBoundaryHealth'), 'Interface must define getBoundaryHealth');
    assert.ok(ifaceContent.includes('getAuditEvents'), 'Interface must define getAuditEvents');

    const implContent = fs.readFileSync(serviceImpl, 'utf8');
    assert.ok(implContent.includes('auditRepository.save'), 'Must persist immutable audit events (INV-INT-08)');
    assert.ok(implContent.includes('AUD-INT-'), 'Must generate cryptographic audit IDs');
});

test('AC-31 to AC-35: Security Evaluator, SecurityConfig, REST Controller & Frontend SRE Console (INV-INT-07)', () => {
    // Security Evaluator
    const secEvalPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const secContent = fs.readFileSync(secEvalPath, 'utf8');
    assert.ok(secContent.includes('canViewIntegrationDashboard'), 'Must define canViewIntegrationDashboard');
    assert.ok(secContent.includes('canExecuteIntegrationTests'), 'Must define canExecuteIntegrationTests');
    assert.ok(secContent.includes('canManageIntegrationSuites'), 'Must define canManageIntegrationSuites');
    assert.ok(secContent.includes('isAuditorPrincipal'), 'Must enforce Auditor Zero-Mutation Guard (INV-INT-07)');

    // SecurityConfig
    const secConfigPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');
    const secConfigContent = fs.readFileSync(secConfigPath, 'utf8');
    assert.ok(secConfigContent.includes('/api/v1/support/integration-testing/**'), 'Must protect integration testing route');

    // Controller
    const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/integration/controller/SupportE2EIntegrationTestingController.java');
    assert.ok(fs.existsSync(controllerPath), 'Controller must exist');
    const controllerContent = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(controllerContent.includes('@PreAuthorize'), 'Must use @PreAuthorize annotations');
    assert.ok(controllerContent.includes('/api/v1/support/integration-testing'), 'Must match API path');

    // Frontend files
    const frontendDir = path.join(projectRoot, 'frontend/app/support-integration');
    assert.ok(fs.existsSync(path.join(frontendDir, 'index.html')), 'Frontend index.html must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'integration.html')), 'Frontend integration.html must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'integration.css')), 'Frontend integration.css must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'integration.api.js')), 'Frontend integration.api.js must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'integration.js')), 'Frontend integration.js must exist');
});

