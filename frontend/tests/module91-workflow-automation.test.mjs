// frontend/tests/module91-workflow-automation.test.mjs
// Acceptance test suite for HirrApp Module 91 - Support Workflow Automation Service & Configurable Rule Execution

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const REPO_ROOT = path.resolve(process.cwd());

test('AC-01 to AC-06: Architecture Catalog & Governance Map exist and specify valid invariants', () => {
    const catalogPath = path.join(REPO_ROOT, 'src/main/resources/architecture/support-workflow-automation-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module.id, 91);
    assert.equal(content.module.code, 'MODULE-91');
    assert.equal(content.module.phase, 19);
    assert.equal(content.module.name, 'Support Workflow Automation Service & Configurable Rule Execution');
    assert.ok(content.capabilities.workflowRules.lifecycleStates.includes('PUBLISHED'));
    assert.ok(content.capabilities.workflowRules.immutableVersionedPublication, 'Must specify immutable versioned publication');
    assert.ok(content.capabilities.securityAndGovernance.auditorZeroMutationGuard, 'Must specify auditor zero-mutation guard');
    assert.ok(content.capabilities.securityAndGovernance.separationOfDuties.authorCannotApproveOwnRule, 'Author cannot approve own rule must be true');

    const mapPath = path.join(REPO_ROOT, 'docs/audits/module91-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('V295_5'), 'Must reference migration V295_5');
    assert.ok(mapContent.includes('Auditor Zero-Mutation Guard'), 'Must document Auditor Zero-Mutation Guard');
    assert.ok(mapContent.includes('Deterministic Evaluation & Allowlisted Condition Registry'), 'Must document allowlisted condition registry');
});

test('AC-07 to AC-12: Triggers and Condition Evaluation allowlist and safety', () => {
    const evaluatorPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/automation/engine/ConditionEvaluator.java');
    const validatorPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/automation/engine/RuleValidator.java');

    assert.ok(fs.existsSync(evaluatorPath), 'ConditionEvaluator must exist');
    assert.ok(fs.existsSync(validatorPath), 'RuleValidator must exist');

    const valContent = fs.readFileSync(validatorPath, 'utf8');
    assert.ok(valContent.includes('ticket.status'), 'Must allowlist ticket.status');
    assert.ok(valContent.includes('ticket.priority'), 'Must allowlist ticket.priority');
    assert.ok(valContent.includes('ticket.urgency'), 'Must allowlist ticket.urgency');
    assert.ok(valContent.includes('TICKET_CREATED'), 'Must support TICKET_CREATED');
    assert.ok(valContent.includes('EQUALS'), 'Must support EQUALS operator');
    assert.ok(valContent.includes('MAX_EVALUATION_DEPTH') || valContent.includes('depth > 10'), 'Must enforce max depth');

    const evalContent = fs.readFileSync(evaluatorPath, 'utf8');
    assert.ok(!evalContent.includes('eval('), 'Must never use eval()');
    assert.ok(!evalContent.includes('Class.forName('), 'Must never use dynamic class loading');
    assert.ok(evalContent.includes('extractFieldValue'), 'Must safely extract allowlisted fields');
});

test('AC-13 to AC-19: Action execution, canonical service calls & loop prevention', () => {
    const execServicePath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/automation/service/impl/AutomationExecutionServiceImpl.java');
    assert.ok(fs.existsSync(execServicePath), 'AutomationExecutionServiceImpl must exist');

    const content = fs.readFileSync(execServicePath, 'utf8');
    assert.ok(content.includes('MAX_CHAIN_DEPTH'), 'Must define MAX_CHAIN_DEPTH for loop prevention');
    assert.ok(content.includes('ticketService'), 'Must inject canonical ticketService');
    assert.ok(content.includes('routingService'), 'Must inject canonical routingService');
    assert.ok(content.includes('assignmentService'), 'Must inject canonical assignmentService');
    assert.ok(content.includes('noteService'), 'Must inject canonical noteService');
    assert.ok(content.includes('notificationService'), 'Must inject canonical notificationService');
    assert.ok(content.includes('dryRun'), 'Must implement dryRun method');
});

test('AC-20 to AC-26: Security Evaluator contains Module 91 methods and Auditor Zero-Mutation Guard', () => {
    const secPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const secContent = fs.readFileSync(secPath, 'utf8');

    assert.ok(secContent.includes('canViewAutomationRules'), 'Must contain canViewAutomationRules');
    assert.ok(secContent.includes('canCreateAutomationRule'), 'Must contain canCreateAutomationRule');
    assert.ok(secContent.includes('canPublishAutomationRule'), 'Must contain canPublishAutomationRule');
    assert.ok(secContent.includes('canApproveAutomationRule'), 'Must contain canApproveAutomationRule');
    assert.ok(secContent.includes('canExecuteAutomationRule'), 'Must contain canExecuteAutomationRule');
    assert.ok(secContent.includes('canViewAutomationExecutions'), 'Must contain canViewAutomationExecutions');

    // Verify Auditor Zero-Mutation Guard
    assert.ok(secContent.includes('if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard'), 'Must enforce Auditor Zero-Mutation Guard');
});

test('AC-27 to AC-30: Database Migration V295_5 contains all required tables and seed data', () => {
    const migrationPath = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_5__support_workflow_automation_service_and_configurable_rule_execution.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V295_5 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    const expectedTables = [
        'aut_rules',
        'aut_rule_versions',
        'aut_rule_approvals',
        'aut_executions',
        'aut_action_executions',
        'aut_audit_events'
    ];

    for (const table of expectedTables) {
        assert.ok(sql.includes(`CREATE TABLE IF NOT EXISTS ${table}`), `Migration must create table ${table}`);
    }

    assert.ok(sql.includes('AUT-RULE-URGENT-TRIAGE'), 'Must seed sample urgent triage rule');
    assert.ok(sql.includes('VER-AUT-RULE-URGENT-TRIAGE-1'), 'Must seed sample immutable rule version');
});

test('AC-31 to AC-35: Frontend workspace files exist and expose proper UI functions', () => {
    const frontendDir = path.join(REPO_ROOT, 'frontend/app/support-workflow-automation');
    assert.ok(fs.existsSync(path.join(frontendDir, 'index.html')), 'index.html must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'dashboard.html')), 'dashboard.html must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'dashboard.css')), 'dashboard.css must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'dashboard.api.js')), 'dashboard.api.js must exist');
    assert.ok(fs.existsSync(path.join(frontendDir, 'dashboard.js')), 'dashboard.js must exist');

    const htmlContent = fs.readFileSync(path.join(frontendDir, 'dashboard.html'), 'utf8');
    assert.ok(htmlContent.includes('tabRules'), 'HTML must contain tabRules');
    assert.ok(htmlContent.includes('tabDryRun'), 'HTML must contain tabDryRun');
    assert.ok(htmlContent.includes('modalCreateRule'), 'HTML must contain modalCreateRule');

    const jsContent = fs.readFileSync(path.join(frontendDir, 'dashboard.js'), 'utf8');
    assert.ok(jsContent.includes('loadDashboardData'), 'JS must have loadDashboardData');
    assert.ok(jsContent.includes('loadRules'), 'JS must have loadRules');
    assert.ok(jsContent.includes('loadExecutions'), 'JS must have loadExecutions');
    assert.ok(jsContent.includes('loadMetadata'), 'JS must have loadMetadata');
});
