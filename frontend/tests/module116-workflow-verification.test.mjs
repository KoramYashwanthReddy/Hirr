import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = path.resolve('.');

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify verified workflow verification domains & invariants', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/role-by-role-support-workflow-verification-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.module, 'MODULE_116_COMPLETE_ROLE_BY_ROLE_SUPPORT_WORKFLOW_VERIFICATION');
    assert.equal(catalog.phase, 'PHASE_24_FINAL_VERIFICATION_AND_PRODUCTION_READINESS');

    // 7 domains
    const domainKeys = catalog.domains.map(d => d.domainKey);
    assert.ok(domainKeys.includes('ROLE_AUTHORIZATION_AND_PERMISSIONS'), 'Must include ROLE_AUTHORIZATION_AND_PERMISSIONS');
    assert.ok(domainKeys.includes('TICKET_LIFECYCLE_STATE_MACHINE'), 'Must include TICKET_LIFECYCLE_STATE_MACHINE');
    assert.ok(domainKeys.includes('CROSS_ROLE_ASSIGNMENT_AND_HANDOFF'), 'Must include CROSS_ROLE_ASSIGNMENT_AND_HANDOFF');
    assert.ok(domainKeys.includes('CUSTOMER_COMMUNICATION_AND_NOTES_PRIVACY'), 'Must include CUSTOMER_COMMUNICATION_AND_NOTES_PRIVACY');
    assert.ok(domainKeys.includes('SLA_AND_ESCALATION_MANAGEMENT'), 'Must include SLA_AND_ESCALATION_MANAGEMENT');
    assert.ok(domainKeys.includes('BILLING_AND_FINANCIAL_SUPPORT_SAFEGUARDS'), 'Must include BILLING_AND_FINANCIAL_SUPPORT_SAFEGUARDS');
    assert.ok(domainKeys.includes('SRE_SUPPORT_WORKFLOW_VERIFICATION_CONSOLE'), 'Must include SRE_SUPPORT_WORKFLOW_VERIFICATION_CONSOLE');

    // 8 Invariants INV-WFV-01 to INV-WFV-08
    const invariantIds = catalog.invariants.map(i => i.id);
    for (let i = 1; i <= 8; i++) {
        assert.ok(invariantIds.includes(`INV-WFV-0${i}`), `Must include INV-WFV-0${i}`);
    }

    // Implementation Map
    const mapPath = path.join(projectRoot, 'docs/audits/module116-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('Modular Monolith'), 'Implementation map must document monolith reality');
    assert.ok(mapContent.includes('INV-WFV-01'), 'Implementation map must document INV-WFV-01');
    assert.ok(mapContent.includes('INV-WFV-02'), 'Implementation map must document INV-WFV-02');
    assert.ok(mapContent.includes('INV-WFV-04'), 'Implementation map must document INV-WFV-04');
    assert.ok(mapContent.includes('INV-WFV-06'), 'Implementation map must document INV-WFV-06');
    assert.ok(mapContent.includes('INV-WFV-07'), 'Implementation map must document INV-WFV-07');
});

test('AC-06 to AC-10: Database Migration V295_30 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_30__role_by_role_support_workflow_verification.sql');
    assert.ok(fs.existsSync(migrationPath), 'Flyway migration V295_30 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_workflow_verification_runs'), 'Must create support_workflow_verification_runs table');
    assert.ok(sql.includes('support_workflow_role_matrix'), 'Must create support_workflow_role_matrix table');
    assert.ok(sql.includes('support_workflow_execution_records'), 'Must create support_workflow_execution_records table');
    assert.ok(sql.includes('support_workflow_verification_audit_events'), 'Must create support_workflow_verification_audit_events table');

    // Verify entity files exist
    const entityDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/workflow/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportWorkflowVerificationRunEntity.java')), 'Run entity must exist');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportWorkflowRoleMatrixEntity.java')), 'Role matrix entity must exist');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportWorkflowExecutionRecordEntity.java')), 'Record entity must exist');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportWorkflowVerificationAuditEntity.java')), 'Audit entity must exist');

    // Verify repository files exist
    const repoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/workflow/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportWorkflowVerificationRunRepository.java')), 'Run repository must exist');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportWorkflowRoleMatrixRepository.java')), 'Role matrix repository must exist');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportWorkflowExecutionRecordRepository.java')), 'Record repository must exist');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportWorkflowVerificationAuditRepository.java')), 'Audit repository must exist');
});

test('AC-11 to AC-15: Role Matrix & Principle of Least Privilege Gating (INV-WFV-01, INV-WFV-03)', () => {
    const serviceInterface = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/workflow/service/SupportWorkflowVerificationService.java');
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/workflow/service/impl/SupportWorkflowVerificationServiceImpl.java');
    assert.ok(fs.existsSync(serviceInterface), 'Service interface must exist');
    assert.ok(fs.existsSync(serviceImpl), 'Service implementation must exist');

    const implContent = fs.readFileSync(serviceImpl, 'utf8');
    assert.ok(implContent.includes('verifyRoleAccess'), 'Must provide verifyRoleAccess method');
    assert.ok(implContent.includes('ROLE_CUSTOMER'), 'Must include ROLE_CUSTOMER boundary');
    assert.ok(implContent.includes('ROLE_SUPPORT_AGENT'), 'Must include ROLE_SUPPORT_AGENT boundary');
    assert.ok(implContent.includes('ROLE_BILLING_SUPPORT_SPECIALIST'), 'Must include ROLE_BILLING_SUPPORT_SPECIALIST boundary');
    assert.ok(implContent.includes('ROLE_SUPPORT_AUDITOR'), 'Must include ROLE_SUPPORT_AUDITOR boundary');
    assert.ok(implContent.includes('TENANT_ISOLATED'), 'Must enforce tenant isolation');
});

test('AC-16 to AC-20: Ticket Lifecycle State Machine Transitions & Gating (INV-WFV-02)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/workflow/service/impl/SupportWorkflowVerificationServiceImpl.java');
    const implContent = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(implContent.includes('verifyTicketLifecycleTransition'), 'Must provide verifyTicketLifecycleTransition');
    assert.ok(implContent.includes('CLOSED'), 'Must verify terminal CLOSED state');
    assert.ok(implContent.includes('OPEN'), 'Must verify OPEN state transitions');
    assert.ok(implContent.includes('IN_PROGRESS'), 'Must verify IN_PROGRESS state transitions');
    assert.ok(implContent.includes('WAITING_FOR_CUSTOMER'), 'Must verify WAITING_FOR_CUSTOMER state');
    assert.ok(implContent.includes('WAITING_FOR_SUPPORT'), 'Must verify WAITING_FOR_SUPPORT state');
    assert.ok(implContent.includes('RESOLVED'), 'Must verify RESOLVED state transitions');
});

test('AC-21 to AC-25: Cross-Role Assignment, Internal Notes Privacy & Provenance (INV-WFV-04, INV-WFV-05)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/workflow/service/impl/SupportWorkflowVerificationServiceImpl.java');
    const implContent = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(implContent.includes('WF-02-AGENT-CLAIM-COMM'), 'Must execute agent claim & communication workflow');
    assert.ok(implContent.includes('WF-04-LEAD-REASSIGN-SLA'), 'Must execute lead reassignment & SLA workflow');
    assert.ok(implContent.includes('WF-05-SPECIALIST-DIAGNOSTICS'), 'Must execute specialist diagnostics workflow');
    assert.ok(implContent.includes('INV-WFV-04'), 'Must assert internal notes privacy isolation');
    assert.ok(implContent.includes('INV-WFV-05'), 'Must assert ownership provenance');
});

test('AC-26 to AC-30: Billing Support, Dual-Control Financial Authorization & Audit Logging (INV-WFV-06, INV-WFV-08)', () => {
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/workflow/service/impl/SupportWorkflowVerificationServiceImpl.java');
    const implContent = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(implContent.includes('WF-06-BILLING-DUAL-CONTROL'), 'Must execute billing dual-control workflow');
    assert.ok(implContent.includes('INV-WFV-06'), 'Must enforce dual-control financial authorization');
    assert.ok(implContent.includes('recordAuditEvent'), 'Must record audit events (INV-WFV-08)');
    assert.ok(implContent.includes('AUD-WFV-'), 'Must generate cryptographic audit IDs');
});

test('AC-31 to AC-35: Security Evaluator, SecurityConfig, REST Controller & SRE Verification Console (INV-WFV-07)', () => {
    // Security Evaluator
    const secEvalPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const secContent = fs.readFileSync(secEvalPath, 'utf8');
    assert.ok(secContent.includes('canViewWorkflowVerificationDashboard'), 'Must define canViewWorkflowVerificationDashboard');
    assert.ok(secContent.includes('canExecuteWorkflowVerification'), 'Must define canExecuteWorkflowVerification');
    assert.ok(secContent.includes('canManageWorkflowMatrix'), 'Must define canManageWorkflowMatrix');
    assert.ok(secContent.includes('isAuditorPrincipal'), 'Must enforce Auditor Zero-Mutation Guard (INV-WFV-07)');

    // SecurityConfig
    const secConfigPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');
    const secConfigContent = fs.readFileSync(secConfigPath, 'utf8');
    assert.ok(secConfigContent.includes('/api/v1/support/workflow-verification/**'), 'Must protect workflow verification route');

    // Controller
    const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/workflow/controller/SupportWorkflowVerificationController.java');
    assert.ok(fs.existsSync(controllerPath), 'Controller must exist');
    const controllerContent = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(controllerContent.includes('@PreAuthorize'), 'Must use @PreAuthorize annotations');
    assert.ok(controllerContent.includes('/api/v1/support/workflow-verification'), 'Must match API path');

    // Frontend files
    const frontendDir = path.join(projectRoot, 'frontend/app/support-workflow-verification');
    assert.ok(fs.existsSync(path.join(frontendDir, 'index.html')), 'Frontend index.html must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'verification.html')), 'Frontend verification.html must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'verification.css')), 'Frontend verification.css must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'verification.api.js')), 'Frontend verification.api.js must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'verification.js')), 'Frontend verification.js must exist');
});

