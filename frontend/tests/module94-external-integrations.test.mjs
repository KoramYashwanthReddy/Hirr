// frontend/tests/module94-external-integrations.test.mjs
// Acceptance test suite for HirrApp Module 94 - External Integration Service, Webhooks & Integration Contract Governance

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const REPO_ROOT = path.resolve(process.cwd());

test('AC-01 to AC-06: Architecture Catalog & Governance Map exist and specify valid invariants', () => {
    const catalogPath = path.join(REPO_ROOT, 'src/main/resources/architecture/external-integration-webhooks-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Architecture catalog must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module.id, 94);
    assert.equal(content.module.code, 'MODULE-94');
    assert.equal(content.module.phase, 19);
    assert.equal(content.module.name, 'External Integration Service, Webhooks & Integration Contract Governance');
    assert.ok(content.capabilities.integrationGovernance.lifecycleStates.includes('REVOKED'));
    assert.ok(content.capabilities.webhookSubscriptions.endpointValidation.ssrfProtectionEnabled, 'Must mandate SSRF protection');
    assert.equal(content.capabilities.integrationGovernance.secretLifecycle.hmacAlgorithm, 'HmacSHA256', 'Must require HMAC-SHA256');
    assert.equal(content.capabilities.integrationGovernance.secretLifecycle.replayWindowSeconds, 300, 'Must enforce 300-second replay window');
    assert.ok(content.capabilities.security.auditorZeroMutationGuard, 'Must enforce auditor zero-mutation guard');

    const mapPath = path.join(REPO_ROOT, 'docs/audits/module94-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('V295_8'), 'Must reference migration V295_8');
    assert.ok(mapContent.includes('Auditor Zero-Mutation Guard'), 'Must document Auditor Zero-Mutation Guard');
    assert.ok(mapContent.includes('support_webhook_deliveries'), 'Must document deliveries table');
});

test('AC-07 to AC-12: Database migration V295_8 structure and schema definitions', () => {
    const migrationPath = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_8__external_integration_service_webhooks_and_contract_governance.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V295_8 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_external_integrations'), 'Must create support_external_integrations table');
    assert.ok(sql.includes('support_webhook_subscriptions'), 'Must create support_webhook_subscriptions table');
    assert.ok(sql.includes('support_webhook_deliveries'), 'Must create support_webhook_deliveries table');
    assert.ok(sql.includes('support_inbound_webhook_records'), 'Must create support_inbound_webhook_records table');
    assert.ok(sql.includes('support_integration_audit_events'), 'Must create support_integration_audit_events table');
    assert.ok(sql.includes('uk_inbound_idempotency'), 'Must declare unique inbound idempotency index');
    assert.ok(sql.includes('INT-DEFAULT-SUPPORT'), 'Must seed default integration');
});

test('AC-13 to AC-18: Domain Entities & JPA Repositories', () => {
    const entityDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/integration/entity');
    const repoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/integration/repository');

    assert.ok(fs.existsSync(path.join(entityDir, 'ExternalIntegrationEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'WebhookSubscriptionEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'WebhookDeliveryEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'InboundWebhookRecordEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'IntegrationAuditEventEntity.java')));

    assert.ok(fs.existsSync(path.join(repoDir, 'ExternalIntegrationRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'WebhookSubscriptionRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'WebhookDeliveryRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'InboundWebhookRecordRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'IntegrationAuditEventRepository.java')));
});

test('AC-19 to AC-24: Security, Cryptography & SSRF Validation', () => {
    const secDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/integration/security');

    const validatorPath = path.join(secDir, 'WebhookEndpointValidator.java');
    assert.ok(fs.existsSync(validatorPath), 'WebhookEndpointValidator must exist');
    const validatorContent = fs.readFileSync(validatorPath, 'utf8');
    assert.ok(validatorContent.includes('169.254.169.254'), 'Must block AWS/GCP cloud metadata IP');
    assert.ok(validatorContent.includes('isLoopbackAddress'), 'Must block loopback addresses');

    const signerPath = path.join(secDir, 'WebhookHmacSigner.java');
    assert.ok(fs.existsSync(signerPath), 'WebhookHmacSigner must exist');
    const signerContent = fs.readFileSync(signerPath, 'utf8');
    assert.ok(signerContent.includes('HmacSHA256'), 'Must use HmacSHA256');
    assert.ok(signerContent.includes('MessageDigest.isEqual'), 'Must use constant-time comparison to prevent timing attacks');
    assert.ok(signerContent.includes('DEFAULT_REPLAY_WINDOW_SECONDS = 300L'), 'Must enforce 5-minute replay window');

    const secretUtilPath = path.join(secDir, 'SecretEncryptionUtil.java');
    assert.ok(fs.existsSync(secretUtilPath), 'SecretEncryptionUtil must exist');
    const utilContent = fs.readFileSync(secretUtilPath, 'utf8');
    assert.ok(utilContent.includes('whsec_'), 'Must use whsec_ prefix');
});

test('AC-25 to AC-30: Event Contract Registry & Domain Services', () => {
    const contractPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/integration/contract/EventContractRegistry.java');
    assert.ok(fs.existsSync(contractPath), 'EventContractRegistry must exist');
    const regContent = fs.readFileSync(contractPath, 'utf8');
    assert.ok(regContent.includes('TICKET_CREATED'), 'Must register TICKET_CREATED');
    assert.ok(regContent.includes('TICKET_STATUS_CHANGED'), 'Must register TICKET_STATUS_CHANGED');
    assert.ok(regContent.includes('INCIDENT_DECLARED'), 'Must register INCIDENT_DECLARED');
    assert.ok(regContent.includes('SLA_BREACH_WARNING'), 'Must register SLA_BREACH_WARNING');

    const serviceDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/integration/service/impl');
    assert.ok(fs.existsSync(path.join(serviceDir, 'ExternalIntegrationServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'WebhookSubscriptionServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'WebhookDeliveryServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'InboundWebhookServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'IntegrationDashboardServiceImpl.java')));
});

test('AC-31 to AC-34: Security Evaluator & REST Controller', () => {
    const evalPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const evalContent = fs.readFileSync(evalPath, 'utf8');
    assert.ok(evalContent.includes('canViewIntegrations'), 'Must declare canViewIntegrations');
    assert.ok(evalContent.includes('canManageIntegrations'), 'Must declare canManageIntegrations');
    assert.ok(evalContent.includes('canRotateIntegrationSecrets'), 'Must declare canRotateIntegrationSecrets');
    assert.ok(evalContent.includes('canRevokeIntegration'), 'Must declare canRevokeIntegration');
    assert.ok(evalContent.includes('canReplayWebhookDeliveries'), 'Must declare canReplayWebhookDeliveries');

    const ctrlPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/integration/controller/ExternalIntegrationController.java');
    assert.ok(fs.existsSync(ctrlPath), 'ExternalIntegrationController must exist');
    const ctrlContent = fs.readFileSync(ctrlPath, 'utf8');
    assert.ok(ctrlContent.includes('@RequestMapping("/api/v1/support/integrations")'));
    assert.ok(ctrlContent.includes('@PreAuthorize("@supportSecurityEvaluator.canManageIntegrations()")'));
    assert.ok(ctrlContent.includes('@PreAuthorize("@supportSecurityEvaluator.canRotateIntegrationSecrets()")'));
    assert.ok(ctrlContent.includes('@PreAuthorize("@supportSecurityEvaluator.canReplayWebhookDeliveries()")'));
});

test('AC-35 to AC-38: Frontend UI & Client API Integration', () => {
    const feDir = path.join(REPO_ROOT, 'frontend/app/support-external-integrations');
    assert.ok(fs.existsSync(path.join(feDir, 'index.html')), 'index.html must exist');
    assert.ok(fs.existsSync(path.join(feDir, 'external-integrations.css')), 'css must exist');
    assert.ok(fs.existsSync(path.join(feDir, 'external-integrations.api.js')), 'api.js must exist');
    assert.ok(fs.existsSync(path.join(feDir, 'external-integrations.js')), 'js must exist');

    const jsContent = fs.readFileSync(path.join(feDir, 'external-integrations.js'), 'utf8');
    assert.ok(jsContent.includes('Auditor Zero-Mutation Guard'), 'UI must enforce Auditor Zero-Mutation Guard');
    assert.ok(jsContent.includes('rotateSecret'), 'UI must implement rotateSecret');
    assert.ok(jsContent.includes('replayDelivery'), 'UI must implement replayDelivery');
});
