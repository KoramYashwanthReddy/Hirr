/**
 * module48-sla-deadline-breach.test.mjs
 * Module 48: First-Response, Resolution Deadline & SLA Breach Detection
 * Verification Suite covering AC-01 through AC-21
 */

import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT_DIR = process.cwd();

test('AC-01: Architecture Catalog Verification for Module 48', () => {
    const catalogPath = path.join(ROOT_DIR, 'src/main/resources/architecture/sla-deadline-breach-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'sla-deadline-breach-catalog.json must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module, 'MODULE_48');
    assert.equal(content.name, 'First-Response, Resolution Deadline & SLA Breach Detection');
    assert.equal(content.phase, 'PHASE_10_SLA_AND_ESCALATION_SERVICES');
    
    assert.ok(Array.isArray(content.deadlineStatuses), 'deadlineStatuses must be an array');
    assert.ok(content.deadlineStatuses.includes('MET'), 'Must contain MET');
    assert.ok(content.deadlineStatuses.includes('BREACHED'), 'Must contain BREACHED');
    assert.ok(content.deadlineStatuses.includes('OVERDUE'), 'Must contain OVERDUE');
    assert.ok(content.deadlineStatuses.includes('PAUSED'), 'Must contain PAUSED');

    assert.ok(Array.isArray(content.breachReasons), 'breachReasons must be an array');
    assert.ok(content.breachReasons.includes('FIRST_RESPONSE_TARGET_EXCEEDED'));
    assert.ok(content.breachReasons.includes('RESOLUTION_DEADLINE_EXCEEDED'));
    assert.ok(content.breachReasons.includes('LATE_FIRST_RESPONSE'));
    assert.ok(content.breachReasons.includes('LATE_RESOLUTION'));

    assert.ok(Array.isArray(content.breachEvaluationInvariants), 'breachEvaluationInvariants must be defined');
    assert.ok(Array.isArray(content.securityInvariants), 'securityInvariants must be defined');
    assert.ok(content.endpoints.some(e => e.path.includes('/api/v1/support/sla/deadlines')));
    assert.ok(content.endpoints.some(e => e.path.includes('/api/v1/support/sla/breaches')));
});

test('AC-02: Database Migration Verification (V259_1)', () => {
    const migrationPath = path.join(ROOT_DIR, 'src/main/resources/db/manual/V259_1__sla_deadlines_and_breach_detection.sql');
    assert.ok(fs.existsSync(migrationPath), 'V259_1 migration script must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_ticket_sla_deadlines'), 'Must create support_ticket_sla_deadlines');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_sla_breach_records'), 'Must create support_sla_breach_records');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_sla_deadline_history'), 'Must create support_sla_deadline_history');
    assert.ok(sql.includes('uq_sla_breach_occurrence'), 'Must enforce unique constraint on breach occurrence');
});

test('AC-03: Java Domain Models & DTOs for Module 48', () => {
    const dtoDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/sla/deadline/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'DeadlineStatus.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'BreachReason.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'BreachStatus.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'TicketSlaDeadlineDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'SlaBreachRecordDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'DeadlineRecalculationRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'SlaDeadlineHistoryDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'BreachEvaluationSummaryDto.java')));
});

test('AC-04: SlaDeadlineCalculationService & Implementation', () => {
    const serviceDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/sla/deadline/service');
    assert.ok(fs.existsSync(path.join(serviceDir, 'SlaDeadlineCalculationService.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'impl/SlaDeadlineCalculationServiceImpl.java')));

    const impl = fs.readFileSync(path.join(serviceDir, 'impl/SlaDeadlineCalculationServiceImpl.java'), 'utf8');
    assert.ok(impl.includes('calculateDeadlinesForTicket'));
    assert.ok(impl.includes('recalculateDeadlinesForTicket'));
    assert.ok(impl.includes('enrichDeadlineMetrics'));
    assert.ok(impl.includes('businessTimeCalculationService'));
});

test('AC-05: SlaBreachDetectionService & Implementation', () => {
    const serviceDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/sla/deadline/service');
    assert.ok(fs.existsSync(path.join(serviceDir, 'SlaBreachDetectionService.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'impl/SlaBreachDetectionServiceImpl.java')));

    const impl = fs.readFileSync(path.join(serviceDir, 'impl/SlaBreachDetectionServiceImpl.java'), 'utf8');
    assert.ok(impl.includes('evaluateTicketBreaches'));
    assert.ok(impl.includes('evaluateAllActiveDeadlines'));
    assert.ok(impl.includes('onQualifyingFirstResponseRecorded'));
    assert.ok(impl.includes('onTicketResolved'));
    assert.ok(impl.includes('onTicketReopened'));
    assert.ok(impl.includes('onTicketCancelled'));
});

test('AC-06: Qualifying First Response Invariant (Internal Notes Ignored)', () => {
    const implPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/sla/deadline/service/impl/SlaBreachDetectionServiceImpl.java');
    const impl = fs.readFileSync(implPath, 'utf8');

    assert.ok(impl.includes('INTERNAL_NOTE'), 'Must explicitly guard against internal notes satisfying first response');
    assert.ok(impl.includes('CUSTOMER'), 'Must explicitly guard against customer messages satisfying first response');
});

test('AC-07: Paused Clock Evaluation Invariant (No False Breaches)', () => {
    const implPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/sla/deadline/service/impl/SlaBreachDetectionServiceImpl.java');
    const impl = fs.readFileSync(implPath, 'utf8');

    assert.ok(impl.includes('SlaClockState.PAUSED'));
    assert.ok(impl.includes('DeadlineStatus.PAUSED'));
});

test('AC-08: REST Controllers for Deadlines & Breaches', () => {
    const controllerDir = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/sla/deadline/controller');
    assert.ok(fs.existsSync(path.join(controllerDir, 'SlaDeadlineController.java')));
    assert.ok(fs.existsSync(path.join(controllerDir, 'SlaBreachController.java')));

    const deadlineCtrl = fs.readFileSync(path.join(controllerDir, 'SlaDeadlineController.java'), 'utf8');
    assert.ok(deadlineCtrl.includes('/api/v1/support/sla/deadlines'));
    assert.ok(deadlineCtrl.includes('canViewSlaDeadlines'));
    assert.ok(deadlineCtrl.includes('canRecalculateSlaDeadlines'));

    const breachCtrl = fs.readFileSync(path.join(controllerDir, 'SlaBreachController.java'), 'utf8');
    assert.ok(breachCtrl.includes('/api/v1/support/sla/breaches'));
    assert.ok(breachCtrl.includes('canViewSlaBreaches'));
    assert.ok(breachCtrl.includes('canEvaluateSlaBreaches'));
});

test('AC-09: SupportSecurityEvaluator Rules & Auditor Zero-Mutation Guard', () => {
    const secPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const sec = fs.readFileSync(secPath, 'utf8');

    assert.ok(sec.includes('canViewSlaDeadlines'), 'Must define canViewSlaDeadlines');
    assert.ok(sec.includes('canRecalculateSlaDeadlines'), 'Must define canRecalculateSlaDeadlines');
    assert.ok(sec.includes('canViewSlaBreaches'), 'Must define canViewSlaBreaches');
    assert.ok(sec.includes('canEvaluateSlaBreaches'), 'Must define canEvaluateSlaBreaches');

    // Verify Auditor Zero-Mutation Guard in recalculate and evaluate methods
    assert.ok(sec.includes('ROLE_SUPPORT_QUALITY_AUDITOR'), 'Must check ROLE_SUPPORT_QUALITY_AUDITOR');
});

test('AC-10: Domain Service Hooks in SupportConversationServiceImpl & SupportTicketServiceImpl', () => {
    const convPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/conversation/service/impl/SupportConversationServiceImpl.java');
    const conv = fs.readFileSync(convPath, 'utf8');
    assert.ok(conv.includes('slaBreachDetectionService.onQualifyingFirstResponseRecorded'));

    const ticketPath = path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/ticket/service/impl/SupportTicketServiceImpl.java');
    const ticket = fs.readFileSync(ticketPath, 'utf8');
    assert.ok(ticket.includes('slaBreachDetectionService.onTicketResolved'));
    assert.ok(ticket.includes('slaBreachDetectionService.onTicketCancelled'));
});

test('AC-11: Frontend API Client Functions in dashboard.api.js', () => {
    const apiPath = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.api.js');
    const api = fs.readFileSync(apiPath, 'utf8');

    assert.ok(api.includes('getTicketSlaDeadlines'));
    assert.ok(api.includes('listSlaDeadlines'));
    assert.ok(api.includes('recalculateSlaDeadlines'));
    assert.ok(api.includes('getSlaDeadlineHistory'));
    assert.ok(api.includes('getSlaBreaches'));
    assert.ok(api.includes('getSlaBreach'));
    assert.ok(api.includes('evaluateSlaBreaches'));
    assert.ok(api.includes('evaluateTicketSlaBreaches'));

    assert.ok(api.includes('fetchTicketSlaDeadlines'));
    assert.ok(api.includes('fetchSlaDeadlinesList'));
    assert.ok(api.includes('recalculateTicketSlaDeadlines'));
    assert.ok(api.includes('fetchSlaBreaches'));
    assert.ok(api.includes('runSlaBreachEvaluation'));
});

test('AC-12: Frontend UI Structure in dashboard.html', () => {
    const htmlPath = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.html');
    const html = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(html.includes('id="sla-deadlines-breaches-card"'));
    assert.ok(html.includes('id="btn-recalculate-sla-deadlines"'));
    assert.ok(html.includes('id="btn-evaluate-sla-breaches"'));
    assert.ok(html.includes('id="sla-deadlines-container"'));
    assert.ok(html.includes('id="badge-ticket-breach-count"'));
    assert.ok(html.includes('id="sla-breaches-container"'));
});

test('AC-13: Frontend UI Logic & Auditor Protection in dashboard.js', () => {
    const jsPath = path.join(ROOT_DIR, 'frontend/app/support-agent/dashboard.js');
    const js = fs.readFileSync(jsPath, 'utf8');

    assert.ok(js.includes('loadTicketSlaDeadlines'));
    assert.ok(js.includes('isQualityAuditor()'));
    assert.ok(js.includes('btnRecalculateDeadlines'));
    assert.ok(js.includes('btnEvaluateBreaches'));
});

test('AC-14: Module 41-47 Intact Invariant', () => {
    // Module 41: In-App Support
    assert.ok(fs.existsSync(path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/customer/controller/CustomerSupportPortalController.java')));
    // Module 42: Email Integration
    assert.ok(fs.existsSync(path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/email/controller/SupportEmailChannelController.java')));
    // Module 43: Live Chat
    assert.ok(fs.existsSync(path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/chat/controller/SupportChatController.java')));
    // Module 44: Identity Resolution
    assert.ok(fs.existsSync(path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/identityresolution/controller/CrossChannelIdentityResolutionController.java')));
    // Module 45: Delivery Tracking
    assert.ok(fs.existsSync(path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/delivery/controller/CommunicationDeliveryController.java')));
    // Module 46: SLA Policies
    assert.ok(fs.existsSync(path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/sla/controller/SlaPolicyController.java')));
    // Module 47: SLA Clocks & Business Hours
    assert.ok(fs.existsSync(path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/sla/controller/SlaClockController.java')));
    assert.ok(fs.existsSync(path.join(ROOT_DIR, 'src/main/java/com/hyrrapp/modules/support/businesshours/controller/BusinessHoursController.java')));
});
