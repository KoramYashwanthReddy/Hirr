// frontend/tests/module95-automation-monitoring.test.mjs
// Acceptance test suite for HirrApp Module 95 - Automation Monitoring, Execution History & Failure Investigation

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { assertSupportModuleReactSurface } from './helpers/support-react-contract.mjs';

const REPO_ROOT = path.resolve(process.cwd());

test('AC-01 to AC-08: Architecture Catalog & Implementation Map specify valid monitoring invariants', () => {
    const catalogPath = path.join(REPO_ROOT, 'src/main/resources/architecture/automation-monitoring-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module.id, 95);
    assert.equal(content.module.code, 'MODULE-95');
    assert.equal(content.module.phase, 19);
    assert.equal(content.module.name, 'Automation Monitoring, Execution History & Failure Investigation');
    assert.ok(content.capabilities.unifiedMonitoring.supportedSources.includes('BACKGROUND_JOB'));
    assert.ok(content.capabilities.unifiedMonitoring.supportedSources.includes('WEBHOOK_DELIVERY'));
    assert.ok(content.capabilities.unifiedMonitoring.normalizedStatuses.includes('DEAD_LETTERED'));
    assert.ok(content.capabilities.delegatedRecovery.backgroundJobRequeue, 'Must support background job requeue');
    assert.ok(content.capabilities.delegatedRecovery.webhookDeliveryReplay, 'Must support webhook replay');
    assert.ok(content.capabilities.security.auditorZeroMutationGuard, 'Must enforce auditor zero-mutation guard');

    const mapPath = path.join(REPO_ROOT, 'docs/audits/module95-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
});

test('AC-09 to AC-15: Database Migration V295_9 & Domain Entities', () => {
    const migrationPath = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_9__automation_monitoring_execution_history_and_failure_investigation.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V295_9 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_automation_investigations'), 'Must create support_automation_investigations');
    assert.ok(sql.includes('support_investigation_notes'), 'Must create support_investigation_notes');
    assert.ok(sql.includes('support_investigation_audit_events'), 'Must create support_investigation_audit_events');
    assert.ok(sql.includes('INV-BASELINE-01'), 'Must seed baseline investigation');

    const entityDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/monitoring/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'AutomationInvestigationEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'InvestigationNoteEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'InvestigationAuditEventEntity.java')));

    const repoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/monitoring/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'AutomationInvestigationRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'InvestigationNoteRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'InvestigationAuditEventRepository.java')));
});

test('AC-16 to AC-22: Source Adapters & Delegated Recovery Services', () => {
    const adapterDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/monitoring/adapter');
    assert.ok(fs.existsSync(path.join(adapterDir, 'AutomationSourceAdapter.java')));
    assert.ok(fs.existsSync(path.join(adapterDir, 'WorkflowAutomationSourceAdapter.java')));
    assert.ok(fs.existsSync(path.join(adapterDir, 'BackgroundJobSourceAdapter.java')));
    assert.ok(fs.existsSync(path.join(adapterDir, 'NotificationDeliverySourceAdapter.java')));
    assert.ok(fs.existsSync(path.join(adapterDir, 'WebhookDeliverySourceAdapter.java')));

    const bgJobAdapterContent = fs.readFileSync(path.join(adapterDir, 'BackgroundJobSourceAdapter.java'), 'utf8');
    assert.ok(bgJobAdapterContent.includes('requeueDeadLetterJob'), 'Must delegate to BackgroundJobRecoveryService.requeueDeadLetterJob');

    const webhookAdapterContent = fs.readFileSync(path.join(adapterDir, 'WebhookDeliverySourceAdapter.java'), 'utf8');
    assert.ok(webhookAdapterContent.includes('replayDelivery'), 'Must delegate to WebhookDeliveryService.replayDelivery');

    const serviceDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/monitoring/service/impl');
    assert.ok(fs.existsSync(path.join(serviceDir, 'AutomationMonitoringServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'FailureInvestigationServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'DelegatedRecoveryServiceImpl.java')));
});

test('AC-23 to AC-26: Security Evaluator & REST Controller Authorization', () => {
    const evalPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const evalContent = fs.readFileSync(evalPath, 'utf8');
    assert.ok(evalContent.includes('canViewMonitoring'), 'Must define canViewMonitoring');
    assert.ok(evalContent.includes('canManageInvestigations'), 'Must define canManageInvestigations');
    assert.ok(evalContent.includes('canPerformRecovery'), 'Must define canPerformRecovery');

    const ctrlPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/monitoring/controller/AutomationMonitoringController.java');
    assert.ok(fs.existsSync(ctrlPath), 'AutomationMonitoringController must exist');
    const ctrlContent = fs.readFileSync(ctrlPath, 'utf8');
    assert.ok(ctrlContent.includes('@RequestMapping("/api/v1/support/monitoring")'));
    assert.ok(ctrlContent.includes('@PreAuthorize("@supportSecurityEvaluator.canViewMonitoring()")'));
    assert.ok(ctrlContent.includes('@PreAuthorize("@supportSecurityEvaluator.canManageInvestigations()")'));
    assert.ok(ctrlContent.includes('@PreAuthorize("@supportSecurityEvaluator.canPerformRecovery()")'));
});

test("AC-27 to AC-30: Frontend Workspace & Client API Integration (React)", () => {
    assertSupportModuleReactSurface({ roles: ["support-admin"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
});

