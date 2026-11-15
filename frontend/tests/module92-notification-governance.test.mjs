// frontend/tests/module92-notification-governance.test.mjs
// Acceptance test suite for HirrApp Module 92 - Notification Service, Templates, Preferences & Delivery Governance

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const REPO_ROOT = path.resolve(process.cwd());

test('AC-01 to AC-06: Architecture Catalog & Governance Map exist and specify valid invariants', () => {
    const catalogPath = path.join(REPO_ROOT, 'src/main/resources/architecture/notification-service-delivery-governance-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module.id, 92);
    assert.equal(content.module.code, 'MODULE-92');
    assert.equal(content.module.phase, 19);
    assert.equal(content.module.name, 'Notification Service, Templates, Preferences & Delivery Governance');
    assert.ok(content.capabilities.templateGovernance.lifecycleStates.includes('PUBLISHED'));
    assert.ok(content.capabilities.templateGovernance.immutableVersionedPublication, 'Must specify immutable versioned publication');
    assert.ok(content.capabilities.templateGovernance.safeRendering.htmlEscaping, 'Must specify HTML escaping');
    assert.ok(content.capabilities.preferenceGovernance.mandatoryOverrideCategories.includes('SECURITY_COMPLIANCE'), 'Must include SECURITY_COMPLIANCE');
    assert.ok(content.capabilities.security.auditorZeroMutationGuard, 'Must specify auditor zero-mutation guard');

    const mapPath = path.join(REPO_ROOT, 'docs/audits/module92-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('V295_6'), 'Must reference migration V295_6');
    assert.ok(mapContent.includes('Auditor Zero-Mutation Guard'), 'Must document Auditor Zero-Mutation Guard');
    assert.ok(mapContent.includes('support_notification_templates'), 'Must document templates entity/table');
});

test('AC-07 to AC-12: Database migration V295_6 structure and schema definitions', () => {
    const migrationPath = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_6__notification_service_templates_preferences_and_delivery_governance.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V295_6 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_notification_templates'), 'Must create support_notification_templates table');
    assert.ok(sql.includes('support_notification_template_versions'), 'Must create support_notification_template_versions table');
    assert.ok(sql.includes('support_notification_preferences'), 'Must create support_notification_preferences table');
    assert.ok(sql.includes('support_notification_policies'), 'Must create support_notification_policies table');
    assert.ok(sql.includes('support_notification_records'), 'Must create support_notification_records table');
    assert.ok(sql.includes('support_notification_deliveries'), 'Must create support_notification_deliveries table');
    assert.ok(sql.includes('support_notification_audit_events'), 'Must create support_notification_audit_events table');
    assert.ok(sql.includes('NOTIF-TMPL-TICKET-CREATED'), 'Must seed default ticket created template');
    assert.ok(sql.includes('SECURITY_COMPLIANCE'), 'Must seed mandatory security compliance policy');
});

test('AC-13 to AC-18: Domain Entities & JPA Repositories', () => {
    const entityDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/notification/entity');
    const repoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/notification/repository');

    assert.ok(fs.existsSync(path.join(entityDir, 'NotificationTemplateEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'NotificationTemplateVersionEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'NotificationPreferenceEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'NotificationPolicyEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'NotificationRecordEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'NotificationDeliveryEntity.java')));

    assert.ok(fs.existsSync(path.join(repoDir, 'NotificationTemplateRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'NotificationTemplateVersionRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'NotificationPreferenceRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'NotificationRecordRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'NotificationDeliveryRepository.java')));
});

test('AC-19 to AC-24: Template Rendering Engine & Safe Variable Interpolation', () => {
    const enginePath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/notification/service/TemplateRenderingEngine.java');
    assert.ok(fs.existsSync(enginePath), 'TemplateRenderingEngine must exist');

    const content = fs.readFileSync(enginePath, 'utf8');
    assert.ok(content.includes('escapeHtml'), 'Must include HTML escaping');
    assert.ok(content.includes('SCRIPT_TAG_PATTERN') || content.includes('<script'), 'Must strip script tags');
    assert.ok(content.includes('DANGEROUS_SCHEMES') || content.includes('javascript:'), 'Must strip dangerous URL schemes');
    assert.ok(content.includes('DEFAULT_ALLOWLISTED_VARIABLES'), 'Must define allowlisted variables');
    assert.ok(!content.includes('eval('), 'Must never use eval()');
});

test('AC-25 to AC-30: Notification Services & Auditor Zero-Mutation Guard', () => {
    const securityPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const secContent = fs.readFileSync(securityPath, 'utf8');

    assert.ok(secContent.includes('canManageNotificationTemplates'), 'Must define canManageNotificationTemplates');
    assert.ok(secContent.includes('canPublishNotificationTemplate'), 'Must define canPublishNotificationTemplate');
    assert.ok(secContent.includes('canManageNotificationPolicies'), 'Must define canManageNotificationPolicies');
    assert.ok(secContent.includes('canDispatchNotifications'), 'Must define canDispatchNotifications');
    assert.ok(secContent.includes('canViewDeliveryGovernance'), 'Must define canViewDeliveryGovernance');
    assert.ok(secContent.includes('Auditor Zero-Mutation Guard'), 'Must enforce Auditor Zero-Mutation Guard in security evaluator');

    const controllerPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/notification/controller/NotificationGovernanceController.java');
    assert.ok(fs.existsSync(controllerPath), 'NotificationGovernanceController must exist');
    const ctrlContent = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(ctrlContent.includes('@RequestMapping("/api/v1/support/notifications")'), 'Must map to /api/v1/support/notifications');
    assert.ok(ctrlContent.includes('@PreAuthorize("@supportSecurityEvaluator.canManageNotificationTemplates()")'), 'Must protect create template');
    assert.ok(ctrlContent.includes('@PreAuthorize("@supportSecurityEvaluator.canPublishNotificationTemplate()")'), 'Must protect publish template');
});

test('AC-31 to AC-38: Frontend Notification Workspace & API Layer', () => {
    const feDir = path.join(REPO_ROOT, 'frontend/app/support-notification-governance');
    assert.ok(fs.existsSync(path.join(feDir, 'index.html')), 'index.html must exist');
    assert.ok(fs.existsSync(path.join(feDir, 'dashboard.html')), 'dashboard.html must exist');
    assert.ok(fs.existsSync(path.join(feDir, 'dashboard.css')), 'dashboard.css must exist');
    assert.ok(fs.existsSync(path.join(feDir, 'dashboard.api.js')), 'dashboard.api.js must exist');
    assert.ok(fs.existsSync(path.join(feDir, 'dashboard.js')), 'dashboard.js must exist');

    const html = fs.readFileSync(path.join(feDir, 'index.html'), 'utf8');
    assert.ok(html.includes('Module 92'), 'Must declare Module 92');
    assert.ok(html.includes('Templates & Versions'), 'Must have Templates tab');
    assert.ok(html.includes('Preferences & Policies'), 'Must have Preferences tab');
    assert.ok(html.includes('Delivery Ledger'), 'Must have Delivery Ledger tab');
    assert.ok(html.includes('Recipient Inbox'), 'Must have Recipient Inbox tab');
    assert.ok(html.includes('Safe Template Preview'), 'Must have Safe Template Preview modal');

    const apiJs = fs.readFileSync(path.join(feDir, 'dashboard.api.js'), 'utf8');
    assert.ok(apiJs.includes('/templates'), 'Must cover /templates');
    assert.ok(apiJs.includes('/preferences'), 'Must cover /preferences');
    assert.ok(apiJs.includes('/dispatch'), 'Must cover /dispatch');
    assert.ok(apiJs.includes('/inbox'), 'Must cover /inbox');
    assert.ok(apiJs.includes('/deliveries'), 'Must cover /deliveries');
});

