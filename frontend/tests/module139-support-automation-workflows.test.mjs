// frontend/tests/module139-support-automation-workflows.test.mjs
// Verification suite for HirrApp Module 139:
// Support Automation Rules, Event-Driven Workflows & Intelligent Escalation

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const REPO_ROOT = path.resolve(process.cwd());

test('Module 139 - Phase One Audit Deliverable, Architecture Catalog & Migration V295_53 exist and specify INV-AUT-01..08', () => {
    const mapPath = path.join(REPO_ROOT, 'docs/audits/module139-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Phase One audit deliverable docs/audits/module139-implementation-map.md must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('V295_53'), 'Implementation map must reference V295_53 migration');
    assert.ok(mapContent.includes('INV-AUT-01') && mapContent.includes('INV-AUT-08'), 'Implementation map must document INV-AUT-01 through INV-AUT-08');

    const catalogPath = path.join(REPO_ROOT, 'src/main/resources/architecture/support-automation-escalation-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Architecture catalog support-automation-escalation-catalog.json must exist');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.module.id, 139);
    assert.equal(catalog.invariants.length, 8);
    assert.equal(catalog.supportedTriggers.length, 21);
    assert.equal(catalog.supportedOperators.length, 15);
    assert.equal(catalog.supportedActions.length, 14);

    const sqlPath = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_53__support_automation_rules_event_workflows_intelligent_escalation.sql');
    assert.ok(fs.existsSync(sqlPath), 'Database migration V295_53 must exist');
    const sql = fs.readFileSync(sqlPath, 'utf8');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_automation_event_dedup'), 'Must create app_automation_event_dedup table');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_automation_escalation_records'), 'Must create app_automation_escalation_records table');
    assert.ok(sql.includes('AUT-RULE-SLA-BREACH-ESCALATE'), 'Must seed SLA breach escalation rule');
    assert.ok(sql.includes('AUT-RULE-WORKLOAD-AUTO-ASSIGN'), 'Must seed workload-aware assignment rule');
});

test('Module 139 - RuleValidator and ConditionEvaluator enforce allowlisted evaluation, injection defense, and advanced operators', () => {
    const validatorPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/automation/engine/RuleValidator.java');
    const evaluatorPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/automation/engine/ConditionEvaluator.java');

    const validatorSrc = fs.readFileSync(validatorPath, 'utf8');
    assert.ok(validatorSrc.includes('SLA_WARNING_THRESHOLD_REACHED'), 'Must support SLA_WARNING_THRESHOLD_REACHED trigger');
    assert.ok(validatorSrc.includes('SLA_BREACHED'), 'Must support SLA_BREACHED trigger');
    assert.ok(validatorSrc.includes('TICKET_UNASSIGNED_DURATION_EXCEEDED'), 'Must support TICKET_UNASSIGNED_DURATION_EXCEEDED trigger');
    assert.ok(validatorSrc.includes('CUSTOMER_RESPONSE_OVERDUE'), 'Must support CUSTOMER_RESPONSE_OVERDUE trigger');
    assert.ok(validatorSrc.includes('ASSIGN_WORKLOAD_AWARE'), 'Must support ASSIGN_WORKLOAD_AWARE action');
    assert.ok(validatorSrc.includes('TRIGGER_SLA_WARNING'), 'Must support TRIGGER_SLA_WARNING action');
    assert.ok(validatorSrc.includes('SEND_CUSTOMER_REMINDER'), 'Must support SEND_CUSTOMER_REMINDER action');
    assert.ok(validatorSrc.includes('EXECUTE_CHILD_WORKFLOW'), 'Must support EXECUTE_CHILD_WORKFLOW action');
    assert.ok(validatorSrc.includes('CLOSE_TICKET'), 'Must support CLOSE_TICKET action');
    assert.ok(validatorSrc.includes('containsDangerousExpression'), 'Must inspect conditions and parameters for script/expression/SQL injection');

    const evaluatorSrc = fs.readFileSync(evaluatorPath, 'utf8');
    assert.ok(evaluatorSrc.includes('DURATION_EXCEEDS_MINUTES'), 'Must evaluate DURATION_EXCEEDS_MINUTES');
    assert.ok(evaluatorSrc.includes('BEFORE_TIMESTAMP') && evaluatorSrc.includes('AFTER_TIMESTAMP'), 'Must evaluate timestamp comparisons');
    assert.ok(evaluatorSrc.includes('"NOT".equals(op)'), 'Must evaluate NOT logical combinator');
    assert.ok(!evaluatorSrc.includes('eval('), 'Must never use eval()');
});

test('Module 139 - AutomationExecutionServiceImpl integrates workload routing, SLA paused-clock guard, event deduplication, and bounded retry', () => {
    const execPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/automation/service/impl/AutomationExecutionServiceImpl.java');
    const execSrc = fs.readFileSync(execPath, 'utf8');

    assert.ok(execSrc.includes('eventDedupRepository'), 'Must deduplicate repeated events via AutomationEventDedupRepository');
    assert.ok(execSrc.includes('escalationRecordRepository'), 'Must prevent duplicate escalations via AutomationEscalationRecordRepository');
    assert.ok(execSrc.includes('agentWorkloadService'), 'Must integrate AgentWorkloadService for ASSIGN_WORKLOAD_AWARE');
    assert.ok(execSrc.includes('ticketSlaClockService'), 'Must integrate TicketSlaClockService for SLA paused-clock checks');
    assert.ok(execSrc.includes('omnichannelPreferenceRepository'), 'Must verify customer communication preferences on SEND_CUSTOMER_REMINDER');
    assert.ok(execSrc.includes('retryExecution'), 'Must implement bounded retryExecution');
    assert.ok(execSrc.includes('cancelExecution'), 'Must implement cancelExecution');
    assert.ok(execSrc.includes('COMPLETED_WITH_ERRORS'), 'Must distinguish partial failures with COMPLETED_WITH_ERRORS');
});

test('Module 139 - REST Controller exposes clone, event ingestion, retry, cancel, and escalation endpoints with @PreAuthorize guards', () => {
    const ctrlPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/automation/controller/SupportWorkflowAutomationController.java');
    const ctrlSrc = fs.readFileSync(ctrlPath, 'utf8');

    assert.ok(ctrlSrc.includes('@PostMapping("/rules/{ruleId}/clone")'), 'Must expose POST /rules/{ruleId}/clone');
    assert.ok(ctrlSrc.includes('@PostMapping("/events")'), 'Must expose POST /events');
    assert.ok(ctrlSrc.includes('@PostMapping("/executions/{executionId}/retry")'), 'Must expose POST /executions/{executionId}/retry');
    assert.ok(ctrlSrc.includes('@PostMapping("/executions/{executionId}/cancel")'), 'Must expose POST /executions/{executionId}/cancel');
    assert.ok(ctrlSrc.includes('@GetMapping("/escalations")'), 'Must expose GET /escalations');
});

test('Module 139 - Frontend Administration UI and API client expose event ingestion, retry/cancel controls, and escalation visibility', () => {
    const apiPath = path.join(REPO_ROOT, 'frontend/app/support-workflow-automation/dashboard.api.js');
    const htmlPath = path.join(REPO_ROOT, 'frontend/app/support-workflow-automation/dashboard.html');
    const jsPath = path.join(REPO_ROOT, 'frontend/app/support-workflow-automation/dashboard.js');

    const apiSrc = fs.readFileSync(apiPath, 'utf8');
    assert.ok(apiSrc.includes('cloneRule('), 'API client must include cloneRule');
    assert.ok(apiSrc.includes('ingestEvent('), 'API client must include ingestEvent');
    assert.ok(apiSrc.includes('retryExecution('), 'API client must include retryExecution');
    assert.ok(apiSrc.includes('cancelExecution('), 'API client must include cancelExecution');
    assert.ok(apiSrc.includes('getEscalationRecords('), 'API client must include getEscalationRecords');

    const htmlSrc = fs.readFileSync(htmlPath, 'utf8');
    assert.ok(htmlSrc.includes('tabEscalations'), 'Dashboard HTML must include tabEscalations');
    assert.ok(htmlSrc.includes('SLA_BREACHED'), 'Dashboard HTML must include SLA_BREACHED trigger');
    assert.ok(htmlSrc.includes('btnIngestEvent'), 'Dashboard HTML must include btnIngestEvent');
    assert.ok(htmlSrc.includes('tbodyEscalations'), 'Dashboard HTML must include tbodyEscalations');

    const jsSrc = fs.readFileSync(jsPath, 'utf8');
    assert.ok(jsSrc.includes('loadEscalationRecords'), 'Dashboard JS must implement loadEscalationRecords');
    assert.ok(jsSrc.includes('window.retryExecution'), 'Dashboard JS must wire window.retryExecution');
    assert.ok(jsSrc.includes('window.cancelExecution'), 'Dashboard JS must wire window.cancelExecution');
    assert.ok(jsSrc.includes('escapeHtml('), 'Dashboard JS must sanitize dynamic content via escapeHtml/textContent');
});
