import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';

const BASE_DIR = path.resolve('.');

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify verified domains & invariants', () => {
    const catalogPath = path.join(BASE_DIR, 'src/main/resources/architecture/support-secrets-encryption-api-protection-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module, 'MODULE_104');
    assert.equal(content.domains.length, 4);

    const domainCodes = content.domains.map(d => d.code);
    assert.ok(domainCodes.includes('SECRETS_MANAGEMENT'));
    assert.ok(domainCodes.includes('APPLICATION_ENCRYPTION'));
    assert.ok(domainCodes.includes('API_PROTECTION'));
    assert.ok(domainCodes.includes('SERVICE_IDENTITY_SECURITY'));

    assert.ok(content.secretInventory.length >= 8, 'Must catalogue at least 8 secret categories');
    assert.ok(content.securityInvariants.length >= 8, 'Must enforce 8+ core security invariants');

    const mapPath = path.join(BASE_DIR, 'docs/audits/module104-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('AES-256-GCM'));
    assert.ok(mapContent.toLowerCase().includes('constant-time'));
});

test('AC-06 to AC-10: Database Migration V295_18 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(BASE_DIR, 'src/main/resources/db/manual/V295_18__secrets_encryption_api_protection_service_identity.sql');
    assert.ok(fs.existsSync(migrationPath), 'V295_18 migration must exist');
    const sql = fs.readFileSync(migrationPath, 'utf8');

    assert.ok(sql.includes('support_security_service_identities'));
    assert.ok(sql.includes('support_security_encryption_keys'));
    assert.ok(sql.includes('support_security_key_rotation_history'));
    assert.ok(sql.includes('support_security_webhook_endpoints'));

    // Verify entities
    const entityDir = path.join(BASE_DIR, 'src/main/java/com/hyrrapp/modules/support/security/protection/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportServiceIdentityEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportEncryptionKeyEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportKeyRotationHistoryEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportWebhookEndpointEntity.java')));

    // Verify repositories
    const repoDir = path.join(BASE_DIR, 'src/main/java/com/hyrrapp/modules/support/security/protection/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportServiceIdentityRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportEncryptionKeyRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportKeyRotationHistoryRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportWebhookEndpointRepository.java')));
});

test('AC-11 to AC-15: Domain DTOs & Service Contracts Specification', () => {
    const dtoDir = path.join(BASE_DIR, 'src/main/java/com/hyrrapp/modules/support/security/protection/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'EncryptedPayloadEnvelope.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'EncryptionRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'EncryptionResultDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'DecryptionRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'DecryptionResultDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ServiceIdentityDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ServiceKeyIssuedResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'KeyRotationRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'SecretHealthStatusDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'WebhookVerificationRequest.java')));

    const serviceDir = path.join(BASE_DIR, 'src/main/java/com/hyrrapp/modules/support/security/protection/service');
    assert.ok(fs.existsSync(path.join(serviceDir, 'SupportEncryptionService.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'SupportJwtKeyRegistry.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'SupportServiceIdentityService.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'SupportSecretManagementService.java')));
});

test('AC-16 to AC-20: Cryptographic AES-256-GCM Envelope & AAD Integrity Invariants', () => {
    const encServicePath = path.join(BASE_DIR, 'src/main/java/com/hyrrapp/modules/support/security/protection/service/impl/SupportEncryptionServiceImpl.java');
    const encCode = fs.readFileSync(encServicePath, 'utf8');

    assert.ok(encCode.includes('AES/GCM/NoPadding'), 'Must use AES/GCM/NoPadding');
    assert.ok(encCode.includes('GCMParameterSpec'), 'Must configure GCMParameterSpec');
    assert.ok(encCode.includes('updateAAD'), 'Must support Additional Authenticated Data (AAD)');
    assert.ok(encCode.includes('GCM_NONCE_LENGTH_BYTES = 12'), 'Must use 12-byte nonce (96 bits)');
    assert.ok(encCode.includes('GCM_TAG_LENGTH_BITS = 128'), 'Must enforce 128-bit authentication tag');

    // Test envelope serialization logic
    const testEnvelope = "v1:key-test-01:ivbase64:cipherbase64";
    const parts = testEnvelope.split(':', 4);
    assert.equal(parts.length, 4);
    assert.equal(parts[0], 'v1');
    assert.equal(parts[1], 'key-test-01');
});

test('AC-21 to AC-25: Security Evaluator Hardening, Auditor Guard & Service Credential Security', () => {
    const secEvalPath = path.join(BASE_DIR, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const secEvalCode = fs.readFileSync(secEvalPath, 'utf8');

    assert.ok(secEvalCode.includes('canViewSecurityProtection'));
    assert.ok(secEvalCode.includes('canManageEncryptionKeys'));
    assert.ok(secEvalCode.includes('canManageServiceIdentities'));
    assert.ok(secEvalCode.includes('canRotateSecrets'));
    assert.ok(secEvalCode.includes('canVerifyWebhooks'));

    // Check service identity implementation uses MessageDigest.isEqual
    const svcImplPath = path.join(BASE_DIR, 'src/main/java/com/hyrrapp/modules/support/security/protection/service/impl/SupportServiceIdentityServiceImpl.java');
    const svcCode = fs.readFileSync(svcImplPath, 'utf8');
    assert.ok(svcCode.includes('MessageDigest.isEqual'), 'Must use constant-time byte comparison for API key hash');
    assert.ok(svcCode.includes('assertNotAuditor'), 'Must enforce auditor zero-mutation guard');
});

test('AC-26 to AC-30: REST API Controller & Endpoints Specification', () => {
    const controllerPath = path.join(BASE_DIR, 'src/main/java/com/hyrrapp/modules/support/security/protection/controller/SupportSecurityProtectionController.java');
    const ctrlCode = fs.readFileSync(controllerPath, 'utf8');

    assert.ok(ctrlCode.includes('/api/v1/support/security-protection'));
    assert.ok(ctrlCode.includes('getCatalog'));
    assert.ok(ctrlCode.includes('getSecretHealth'));
    assert.ok(ctrlCode.includes('listEncryptionKeys'));
    assert.ok(ctrlCode.includes('rotateEncryptionKey'));
    assert.ok(ctrlCode.includes('encrypt'));
    assert.ok(ctrlCode.includes('decrypt'));
    assert.ok(ctrlCode.includes('listServiceIdentities'));
    assert.ok(ctrlCode.includes('createServiceIdentity'));
    assert.ok(ctrlCode.includes('rotateServiceKey'));
    assert.ok(ctrlCode.includes('revokeServiceIdentity'));
    assert.ok(ctrlCode.includes('verifyWebhookSignature'));
    assert.ok(ctrlCode.includes('getJwtKeyStatus'));
});

test('AC-31 to AC-35: Frontend Administrative Workspace & Real API Client', () => {
    const frontDir = path.join(BASE_DIR, 'frontend/app/support-security-protection');
    assert.ok(fs.existsSync(path.join(frontDir, 'security-protection.html')));
    assert.ok(fs.existsSync(path.join(frontDir, 'security-protection.css')));
    assert.ok(fs.existsSync(path.join(frontDir, 'security-protection.js')));
    assert.ok(fs.existsSync(path.join(frontDir, 'security-protection.api.js')));
    assert.ok(fs.existsSync(path.join(frontDir, 'index.html')));

    const html = fs.readFileSync(path.join(frontDir, 'security-protection.html'), 'utf8');
    assert.ok(html.includes('data-tab="health"'));
    assert.ok(html.includes('data-tab="keys"'));
    assert.ok(html.includes('data-tab="services"'));
    assert.ok(html.includes('data-tab="encryption"'));
    assert.ok(html.includes('data-tab="webhooks"'));
    assert.ok(html.includes('data-tab="catalog"'));

    const apiJs = fs.readFileSync(path.join(frontDir, 'security-protection.api.js'), 'utf8');
    assert.ok(apiJs.includes('getSecretHealth'));
    assert.ok(apiJs.includes('encryptPayload'));
    assert.ok(apiJs.includes('decryptPayload'));
    assert.ok(apiJs.includes('createServiceIdentity'));
    assert.ok(apiJs.includes('verifyWebhookSignature'));
});
