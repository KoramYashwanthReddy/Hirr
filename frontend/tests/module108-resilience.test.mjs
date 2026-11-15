import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = path.resolve('.');

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify verified resilience domains & invariants', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/resilience-patterns-timeouts-circuit-breakers-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.module, 'MODULE_108_RESILIENCE_PATTERNS_TIMEOUTS_CIRCUIT_BREAKERS_FAILURE_ISOLATION');
    assert.equal(catalog.phase, 'PHASE_22_RELIABILITY_OBSERVABILITY_PERFORMANCE');

    // 7 domains
    const domainIds = catalog.domains.map(d => d.domainKey);
    assert.ok(domainIds.includes('TIMEOUT_GOVERNANCE'), 'Must include TIMEOUT_GOVERNANCE');
    assert.ok(domainIds.includes('CIRCUIT_BREAKER_ORCHESTRATION'), 'Must include CIRCUIT_BREAKER_ORCHESTRATION');
    assert.ok(domainIds.includes('BOUNDED_RETRY_ENGINE'), 'Must include BOUNDED_RETRY_ENGINE');
    assert.ok(domainIds.includes('BULKHEAD_FAILURE_ISOLATION'), 'Must include BULKHEAD_FAILURE_ISOLATION');
    assert.ok(domainIds.includes('CONTROLLED_FALLBACKS'), 'Must include CONTROLLED_FALLBACKS');
    assert.ok(domainIds.includes('FAILURE_CLASSIFICATION'), 'Must include FAILURE_CLASSIFICATION');
    assert.ok(domainIds.includes('RESILIENCE_OPERATIONS_CONSOLE'), 'Must include RESILIENCE_OPERATIONS_CONSOLE');

    // 8 Invariants INV-RES-01 to INV-RES-08
    const invariantIds = catalog.invariants.map(i => i.id);
    assert.ok(invariantIds.includes('INV-RES-01'), 'Must include INV-RES-01');
    assert.ok(invariantIds.includes('INV-RES-02'), 'Must include INV-RES-02');
    assert.ok(invariantIds.includes('INV-RES-03'), 'Must include INV-RES-03');
    assert.ok(invariantIds.includes('INV-RES-04'), 'Must include INV-RES-04');
    assert.ok(invariantIds.includes('INV-RES-05'), 'Must include INV-RES-05');
    assert.ok(invariantIds.includes('INV-RES-06'), 'Must include INV-RES-06');
    assert.ok(invariantIds.includes('INV-RES-07'), 'Must include INV-RES-07');
    assert.ok(invariantIds.includes('INV-RES-08'), 'Must include INV-RES-08');

    // Implementation Map
    const mapPath = path.join(projectRoot, 'docs/audits/module108-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('INV-RES-01'), 'Implementation map must document INV-RES-01');
    assert.ok(mapContent.includes('INV-RES-03'), 'Implementation map must document INV-RES-03');
});

test('AC-06 to AC-10: Database Migration V295_22 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_22__resilience_patterns_timeouts_circuit_breakers.sql');
    assert.ok(fs.existsSync(migrationPath), 'Flyway migration V295_22 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_resilience_policies'), 'Must create support_resilience_policies table');
    assert.ok(sql.includes('support_resilience_circuit_states'), 'Must create support_resilience_circuit_states table');
    assert.ok(sql.includes('support_resilience_events'), 'Must create support_resilience_events table');
    assert.ok(sql.includes('idx_res_policy_id'), 'Must create policy_id index');

    // Entities
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/resilience/entity/SupportResiliencePolicyEntity.java')), 'SupportResiliencePolicyEntity must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/resilience/entity/SupportResilienceCircuitStateEntity.java')), 'SupportResilienceCircuitStateEntity must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/resilience/entity/SupportResilienceEventEntity.java')), 'SupportResilienceEventEntity must exist');

    // Repositories
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/resilience/repository/SupportResiliencePolicyRepository.java')), 'SupportResiliencePolicyRepository must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/resilience/repository/SupportResilienceCircuitStateRepository.java')), 'SupportResilienceCircuitStateRepository must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/resilience/repository/SupportResilienceEventRepository.java')), 'SupportResilienceEventRepository must exist');
});

test('AC-11 to AC-15: Bounded Timeout Governance & Circuit Breakers (INV-RES-01, INV-RES-02)', () => {
    const serviceImplPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/resilience/service/impl/SupportResilienceManagementServiceImpl.java');
    assert.ok(fs.existsSync(serviceImplPath), 'SupportResilienceManagementServiceImpl must exist');

    const content = fs.readFileSync(serviceImplPath, 'utf8');
    assert.ok(content.includes('overallDeadlineMs'), 'Must enforce overallDeadlineMs budget');
    assert.ok(content.includes('responseTimeoutMs'), 'Must validate responseTimeoutMs');
    assert.ok(content.includes('CIRCUIT_REJECTED'), 'Must fast-fail calls when circuit breaker is OPEN');
    assert.ok(content.includes('tripCircuit'), 'Must support manual circuit tripping');
    assert.ok(content.includes('resetCircuit'), 'Must support manual circuit reset');
});

test('AC-16 to AC-20: Bounded Retries & Non-Idempotent Mutation Protection (INV-RES-03, INV-RES-05)', () => {
    const serviceImplPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/resilience/service/impl/SupportResilienceManagementServiceImpl.java');
    const content = fs.readFileSync(serviceImplPath, 'utf8');

    assert.ok(content.includes('NON_IDEMPOTENT_MUTATION'), 'Must support non-idempotent mutation scenario');
    assert.ok(content.includes('attempts = 1;'), 'Must enforce strict single attempt for non-idempotent operations');
    assert.ok(content.includes('RETRY_PREVENTED'), 'Must record RETRY_PREVENTED event');
    assert.ok(content.includes('bulkheadMaxConcurrent'), 'Must enforce bulkhead concurrency limits');
});

test('AC-21 to AC-25: Safe Fallbacks & Audit Events (INV-RES-04, INV-RES-08)', () => {
    const serviceImplPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/resilience/service/impl/SupportResilienceManagementServiceImpl.java');
    const content = fs.readFileSync(serviceImplPath, 'utf8');

    assert.ok(content.includes('INV-RES-04 Guard: Fallback suppressed for security/financial authoritative dependency'), 'Must prohibit fabricated fallbacks for auth/payment');
    assert.ok(content.includes('recordResilienceEvent'), 'Must persist resilience audit events');
    assert.ok(content.includes('correlationId'), 'Events must capture correlationId');
    assert.ok(content.includes('getDashboardSummary'), 'Must compile dashboard summary KPIs');
});

test('AC-26 to AC-30: REST Controller & Security Evaluator with Auditor Zero-Mutation Guard (INV-RES-07)', () => {
    const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/resilience/controller/SupportResilienceController.java');
    assert.ok(fs.existsSync(controllerPath), 'SupportResilienceController must exist');

    const controllerContent = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(controllerContent.includes('/api/v1/support/resilience'), 'Controller must map to /api/v1/support/resilience');
    assert.ok(controllerContent.includes('/dashboard/summary'), 'Controller must expose summary endpoint');
    assert.ok(controllerContent.includes('/circuits/{dependencyId}/trip'), 'Controller must expose circuit trip endpoint');
    assert.ok(controllerContent.includes('/circuits/{dependencyId}/reset'), 'Controller must expose circuit reset endpoint');
    assert.ok(controllerContent.includes('/policies/{policyId}/simulate'), 'Controller must expose simulation endpoint');

    // Security Evaluator
    const evalPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const evalContent = fs.readFileSync(evalPath, 'utf8');
    assert.ok(evalContent.includes('canViewResilienceDashboard'), 'Evaluator must implement canViewResilienceDashboard');
    assert.ok(evalContent.includes('canManageResiliencePolicies'), 'Evaluator must implement canManageResiliencePolicies');
    assert.ok(evalContent.includes('canExecuteResilienceOperations'), 'Evaluator must implement canExecuteResilienceOperations');
    assert.ok(evalContent.includes('denied resilience operational action'), 'Evaluator must log auditor mutation denial');
});

test('AC-31 to AC-35: Frontend Administrative Workspace & SRE Console', () => {
    const htmlPath = path.join(projectRoot, 'frontend/app/support-resilience/index.html');
    assert.ok(fs.existsSync(htmlPath), 'index.html must exist');

    const htmlContent = fs.readFileSync(htmlPath, 'utf8');
    assert.ok(htmlContent.includes('Resilience, Circuit Breakers &amp; Failure Isolation'), 'HTML must have title');
    assert.ok(htmlContent.includes('tab-circuits'), 'HTML must have circuits tab');
    assert.ok(htmlContent.includes('tab-policies'), 'HTML must have policies tab');
    assert.ok(htmlContent.includes('tab-events'), 'HTML must have events tab');
    assert.ok(htmlContent.includes('tab-catalog'), 'HTML must have catalog tab');

    const cssPath = path.join(projectRoot, 'frontend/app/support-resilience/resilience.css');
    assert.ok(fs.existsSync(cssPath), 'CSS file must exist');

    const jsPath = path.join(projectRoot, 'frontend/app/support-resilience/resilience.js');
    assert.ok(fs.existsSync(jsPath), 'JS file must exist');

    const apiPath = path.join(projectRoot, 'frontend/app/support-resilience/resilience.api.js');
    assert.ok(fs.existsSync(apiPath), 'API client file must exist');
});

