/**
 * module49-escalation-routing.test.mjs
 * Module 49: Escalation Service, Multi-Level Routing & Ownership Transfer
 * Verification Suite covering AC-01 through AC-21
 */

import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT_DIR = process.cwd();

test('AC-01: Fixed Module 49 Identity Preserved in Architecture Catalog', () => {
    const catalogPath = path.join(ROOT_DIR, 'src/main/resources/architecture/escalation-routing-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'escalation-routing-catalog.json must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module, 'MODULE_49');
    assert.equal(content.name, 'Escalation Service, Multi-Level Routing & Ownership Transfer');
    assert.equal(content.phase, 'PHASE_10_SLA_AND_ESCALATION_SERVICES');

    assert.ok(Array.isArray(content.escalationStates), 'escalationStates must be an array');
    assert.ok(content.escalationStates.includes('ASSIGNED'));
    assert.ok(content.escalationStates.includes('AWAITING_ACKNOWLEDGEMENT'));
    assert.ok(content.escalationStates.includes('ESCALATED'));
    assert.ok(content.escalationStates.includes('COMPLETED'));

    assert.ok(Array.isArray(content.escalationTriggerTypes), 'escalationTriggerTypes must be an array');
    assert.ok(content.escalationTriggerTypes.includes('SLA_FIRST_RESPONSE_BREACH'));
    assert.ok(content.escalationTriggerTypes.includes('SLA_RESOLUTION_BREACH'));
    assert.ok(content.escalationTriggerTypes.includes('CRITICAL_SEVERITY'));
    assert.ok(content.escalationTriggerTypes.includes('MANUAL_ESCALATION'));

    assert.ok(Array.isArray(content.escalationTargetTypes), 'escalationTargetTypes must be an array');
    assert.ok(content.escalationTargetTypes.includes('QUEUE'));
    assert.ok(content.escalationTargetTypes.includes('TEAM'));
    assert.ok(content.escalationTargetTypes.includes('SUPPORT_MANAGER'));
    assert.ok(content.escalationTargetTypes.includes('ESCALATION_MANAGER'));

    assert.ok(content.endpoints.some(e => e.path === '/api/v1/support/escalations/policies'));
    assert.ok(content.endpoints.some(e => e.path === '/api/v1/support/escalations/trigger'));
});

test('AC-02: Database Migration Verification (V260_1)', () => {
    const migrationPath = path.join(ROOT_DIR, 'src/main/resources/db/manual/V260_1__escalation_routing_and_ownership_transfer.sql');
    assert.ok(fs.existsSync(migrationPath), 'V260_1 migration script must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_escalation_policies'), 'Must create support_escalation_policies');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_escalation_levels'), 'Must create support_escalation_levels');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_escalation_instances'), 'Must create support_escalation_instances');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_escalation_history'), 'Must create support_escalation_history');
    assert.ok(sql.includes('uq_esc_trigger_event'), 'Must enforce unique constraint on ticket escalation trigger');
    assert.ok(sql.includes('uq_esc_level_order'), 'Must enforce unique level ordering');
    assert.ok(sql.includes('ESC-POL-CRIT-SLA'), 'Must seed default critical SLA policy');
});

test('AC-03: Java Domain Models & DTOs for Escalation', () => {
    const dtoDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/escalation/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'EscalationState.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'EscalationTriggerType.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'EscalationTargetType.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'EscalationActionType.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'EscalationPolicyDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'EscalationLevelDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'EscalationInstanceDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'EscalationHistoryDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreateEscalationPolicyRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'UpdateEscalationPolicyRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'TriggerEscalationRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'EscalationPolicyValidationResultDto.java')));
});

test('AC-04: EscalationPolicyService Implementation & Lifecycle Management', () => {
    const serviceDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/escalation/service');
    assert.ok(fs.existsSync(path.join(serviceDir, 'EscalationPolicyService.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'impl/EscalationPolicyServiceImpl.java')));

    const impl = fs.readFileSync(path.join(serviceDir, 'impl/EscalationPolicyServiceImpl.java'), 'utf8');
    assert.ok(impl.includes('createPolicy'));
    assert.ok(impl.includes('updatePolicy'));
    assert.ok(impl.includes('validatePolicy'));
    assert.ok(impl.includes('activatePolicy'));
    assert.ok(impl.includes('deactivatePolicy'));
    assert.ok(impl.includes('resolveApplicablePolicy'));
});

test('AC-05: EscalationExecutionService & Multi-Level Routing Engine', () => {
    const serviceDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/escalation/service');
    assert.ok(fs.existsSync(path.join(serviceDir, 'EscalationExecutionService.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'impl/EscalationExecutionServiceImpl.java')));

    const impl = fs.readFileSync(path.join(serviceDir, 'impl/EscalationExecutionServiceImpl.java'), 'utf8');
    assert.ok(impl.includes('triggerEscalation'));
    assert.ok(impl.includes('acknowledgeEscalation'));
    assert.ok(impl.includes('advanceEscalation'));
    assert.ok(impl.includes('retryEscalation'));
    assert.ok(impl.includes('cancelEscalation'));
});

test('AC-06: Reuse of SupportAssignmentService for Ownership Transfer', () => {
    const implPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/escalation/service/impl/EscalationExecutionServiceImpl.java');
    const impl = fs.readFileSync(implPath, 'utf8');

    assert.ok(impl.includes('supportAssignmentService.transferTicket'), 'Must delegate ownership transfer to SupportAssignmentService');
    assert.ok(impl.includes('previousAssigneeId'), 'Must preserve previous assignee ID in escalation record');
});

test('AC-07: Idempotency & Circular Routing Protections', () => {
    const implPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/escalation/service/impl/EscalationExecutionServiceImpl.java');
    const impl = fs.readFileSync(implPath, 'utf8');

    assert.ok(impl.includes('Idempotent trigger: returning existing escalation'), 'Must short-circuit duplicate trigger events');
    assert.ok(impl.includes('Circular routing protection'), 'Must reject routing to current assignee or trigger fallback');
});

test('AC-08: REST Controllers for Policies and Escalation Execution', () => {
    const controllerDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/escalation/controller');
    assert.ok(fs.existsSync(path.join(controllerDir, 'EscalationPolicyController.java')));
    assert.ok(fs.existsSync(path.join(controllerDir, 'EscalationExecutionController.java')));

    const polCtrl = fs.readFileSync(path.join(controllerDir, 'EscalationPolicyController.java'), 'utf8');
    assert.ok(polCtrl.includes('/api/v1/support/escalations/policies'));
    assert.ok(polCtrl.includes('canViewEscalationPolicies'));
    assert.ok(polCtrl.includes('canManageEscalationPolicies'));

    const exeCtrl = fs.readFileSync(path.join(controllerDir, 'EscalationExecutionController.java'), 'utf8');
    assert.ok(exeCtrl.includes('/api/v1/support/escalations'));
    assert.ok(exeCtrl.includes('canViewEscalations'));
    assert.ok(exeCtrl.includes('canTriggerEscalation'));
    assert.ok(exeCtrl.includes('canAcknowledgeEscalation'));
    assert.ok(exeCtrl.includes('canAdvanceEscalation'));
    assert.ok(exeCtrl.includes('canCancelEscalation'));
});

test('AC-09: SupportSecurityEvaluator & Auditor Zero-Mutation Guard for Escalation', () => {
    const secPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const sec = fs.readFileSync(secPath, 'utf8');

    assert.ok(sec.includes('canViewEscalationPolicies'), 'Must define canViewEscalationPolicies');
    assert.ok(sec.includes('canManageEscalationPolicies'), 'Must define canManageEscalationPolicies');
    assert.ok(sec.includes('canViewEscalations'), 'Must define canViewEscalations');
    assert.ok(sec.includes('canTriggerEscalation'), 'Must define canTriggerEscalation');
    assert.ok(sec.includes('canAcknowledgeEscalation'), 'Must define canAcknowledgeEscalation');
    assert.ok(sec.includes('canAdvanceEscalation'), 'Must define canAdvanceEscalation');
    assert.ok(sec.includes('canCancelEscalation'), 'Must define canCancelEscalation');

    // Verify Auditor Zero-Mutation Guard
    assert.ok(sec.includes('Auditor zero-mutation guard: Auditor attempted escalation'));
});

test('AC-10: Frontend API Client in dashboard.api.js', () => {
    const apiPath = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.api.js');
    const api = fs.readFileSync(apiPath, 'utf8');

    assert.ok(api.includes('getEscalationPolicies'));
    assert.ok(api.includes('getTicketEscalations'));
    assert.ok(api.includes('triggerEscalation'));
    assert.ok(api.includes('acknowledgeEscalation'));
    assert.ok(api.includes('advanceEscalation'));
    assert.ok(api.includes('cancelEscalation'));

    assert.ok(api.includes('fetchEscalationPolicies'));
    assert.ok(api.includes('fetchTicketEscalations'));
    assert.ok(api.includes('triggerTicketEscalation'));
    assert.ok(api.includes('acknowledgeTicketEscalation'));
    assert.ok(api.includes('advanceTicketEscalation'));
    assert.ok(api.includes('cancelTicketEscalation'));
});

test('AC-11: Frontend UI Card Structure in dashboard.html', () => {
    const htmlPath = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.html');
    const html = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(html.includes('id="sla-escalations-card"'));
    assert.ok(html.includes('id="btn-trigger-ticket-escalation"'));
    assert.ok(html.includes('id="btn-refresh-escalations"'));
    assert.ok(html.includes('id="ticket-escalations-container"'));
    assert.ok(html.includes('id="badge-escalation-policy-count"'));
    assert.ok(html.includes('id="container-escalation-policies-list"'));
});

test('AC-12: Frontend UI Logic & Auditor Protection in dashboard.js', () => {
    const jsPath = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.js');
    const js = fs.readFileSync(jsPath, 'utf8');

    assert.ok(js.includes('loadTicketEscalations'));
    assert.ok(js.includes('loadEscalationPoliciesList'));
    assert.ok(js.includes('btnTriggerEscalation'));
    assert.ok(js.includes('btnRefreshEscalations'));
    assert.ok(js.includes('isQualityAuditor()'));
});

test('AC-13: Module 46-48 Intact Invariant (Phase 10 Foundation)', () => {
    // Module 46
    assert.ok(fs.existsSync(path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/sla/controller/SlaPolicyController.java')));
    // Module 47
    assert.ok(fs.existsSync(path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/businesshours/controller/BusinessHoursController.java')));
    assert.ok(fs.existsSync(path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/sla/controller/SlaClockController.java')));
    // Module 48
    assert.ok(fs.existsSync(path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/sla/deadline/controller/SlaDeadlineController.java')));
    assert.ok(fs.existsSync(path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/sla/deadline/controller/SlaBreachController.java')));
});

test('AC-14: Phase 11 Scope Boundary Protection (No Premature Phase 11 Features)', () => {
    // Verify no premature Phase 11 packages exist
    const phase11Path = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/customersuccess');
    assert.ok(!fs.existsSync(phase11Path), 'Phase 11 Customer Success must not be prematurely implemented');
});

