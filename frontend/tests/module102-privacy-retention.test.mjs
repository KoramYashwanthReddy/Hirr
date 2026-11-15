// frontend/tests/module102-privacy-retention.test.mjs
// Acceptance test suite for HirrApp Module 102 — Privacy Requests, Data Retention, Redaction & Secure Deletion

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const REPO_ROOT = path.resolve(process.cwd());

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify verified domains & invariants', () => {
    const catalogPath = path.join(REPO_ROOT, 'src/main/resources/architecture/privacy-requests-retention-redaction-deletion-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Privacy Catalog must exist');

    const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(content.module, '102');
    assert.equal(content.summary.moduleCode, 'MOD-102');
    assert.ok(content.phase.includes('Phase 21'));
    assert.ok(content.summary.domains.includes('PRIVACY_REQUESTS'));
    assert.ok(content.summary.domains.includes('RETENTION_GOVERNANCE'));
    assert.ok(content.summary.domains.includes('SECURE_DELETION_REDACTION'));
    assert.ok(content.summary.domains.includes('LEGAL_HOLDS'));

    // Check request categories
    assert.ok(content.summary.supportedRequestCategories.includes('ACCESS'));
    assert.ok(content.summary.supportedRequestCategories.includes('EXPORT'));
    assert.ok(content.summary.supportedRequestCategories.includes('DELETION'));
    assert.ok(content.summary.supportedRequestCategories.includes('CORRECTION'));

    // Check lifecycle states
    assert.ok(content.summary.requestLifecycleStates.includes('SUBMITTED'));
    assert.ok(content.summary.requestLifecycleStates.includes('IDENTITY_VERIFICATION_REQUIRED'));
    assert.ok(content.summary.requestLifecycleStates.includes('VERIFIED'));
    assert.ok(content.summary.requestLifecycleStates.includes('UNDER_REVIEW'));
    assert.ok(content.summary.requestLifecycleStates.includes('APPROVED'));
    assert.ok(content.summary.requestLifecycleStates.includes('PROCESSING'));
    assert.ok(content.summary.requestLifecycleStates.includes('COMPLETED'));

    // Check retention anchors and actions
    assert.ok(content.summary.supportedRetentionAnchors.includes('RECORD_CREATION'));
    assert.ok(content.summary.supportedRetentionAnchors.includes('CASE_CLOSURE'));
    assert.ok(content.summary.supportedPostRetentionActions.includes('SECURE_DELETE'));
    assert.ok(content.summary.supportedPostRetentionActions.includes('ANONYMIZE'));

    // Check core invariants
    assert.ok(content.invariants.some(i => i.includes('Identity Verification')));
    assert.ok(content.invariants.some(i => i.includes('Legal Hold Preservation Override')));
    assert.ok(content.invariants.some(i => i.includes('Non-Destructive Dry Run')));
    assert.ok(content.invariants.some(i => i.includes('Auditor Zero-Mutation Guard')));
    assert.ok(content.invariants.some(i => i.includes('Privacy-Preserving Audit Trail')));

    const mapPath = path.join(REPO_ROOT, 'docs/audits/module102-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('V295_16'), 'Must reference migration V295_16');
    assert.ok(mapContent.includes('/api/v1/support/privacy/requests'), 'Must document requests endpoint');
    assert.ok(mapContent.includes('/api/v1/support/privacy/policies'), 'Must document policies endpoint');
    assert.ok(mapContent.includes('/api/v1/support/privacy/holds'), 'Must document holds endpoint');
    assert.ok(mapContent.includes('/api/v1/support/privacy/discovery'), 'Must document discovery endpoint');
});

test('AC-06 to AC-10: Database Migration V295_16 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_16__privacy_requests_data_retention_redaction_deletion.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V295_16 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_privacy_requests'), 'Must create requests table');
    assert.ok(sql.includes('support_privacy_retention_policies'), 'Must create retention policies table');
    assert.ok(sql.includes('support_privacy_legal_holds'), 'Must create legal holds table');
    assert.ok(sql.includes('support_privacy_audit_events'), 'Must create privacy audit events table');
    assert.ok(sql.includes('idx_spr_request_id'), 'Must create request_id index');
    assert.ok(sql.includes('idx_sprp_policy_id'), 'Must create policy_id index');
    assert.ok(sql.includes('idx_splh_hold_id'), 'Must create hold_id index');
    assert.ok(sql.includes('idx_spae_event_id'), 'Must create event_id index');
    assert.ok(sql.includes('RET-POL-TICKETS'), 'Must seed default ticket retention policy');
    assert.ok(sql.includes('RET-POL-ATTACHMENTS'), 'Must seed default attachment retention policy');
    assert.ok(sql.includes('RET-POL-EXPORTS'), 'Must seed default export retention policy');

    const entityDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/privacy/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportPrivacyRequestEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportPrivacyRetentionPolicyEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportPrivacyLegalHoldEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'SupportPrivacyAuditEventEntity.java')));

    const repoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/privacy/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportPrivacyRequestRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportPrivacyRetentionPolicyRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportPrivacyLegalHoldRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'SupportPrivacyAuditEventRepository.java')));
});

test('AC-11 to AC-15: DTOs & Complete Service Layer Interface', () => {
    const dtoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/privacy/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreatePrivacyRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'VerifyPrivacyIdentityRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ReviewPrivacyRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ProcessPrivacyRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'PrivacyRequestSummaryDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'DataDiscoverySummaryDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RetentionPolicyDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreateRetentionPolicyRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RetentionEvaluationResultDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ExecuteRetentionRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RetentionExecutionResultDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'LegalHoldDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreateLegalHoldRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ReleaseLegalHoldRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'PrivacyAuditEventDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'PrivacyCatalogDto.java')));

    const servicePath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/privacy/service/SupportPrivacyLifecycleService.java');
    assert.ok(fs.existsSync(servicePath));
    const serviceContent = fs.readFileSync(servicePath, 'utf8');
    assert.ok(serviceContent.includes('createPrivacyRequest'));
    assert.ok(serviceContent.includes('verifyIdentity'));
    assert.ok(serviceContent.includes('reviewPrivacyRequest'));
    assert.ok(serviceContent.includes('processPrivacyRequest'));
    assert.ok(serviceContent.includes('discoverPersonalData'));
    assert.ok(serviceContent.includes('evaluateRetentionPolicy'));
    assert.ok(serviceContent.includes('executeRetentionPolicy'));
    assert.ok(serviceContent.includes('createLegalHold'));
    assert.ok(serviceContent.includes('releaseLegalHold'));
});

test('AC-16 to AC-20: Service Implementation Guarantees & Privacy Invariants', () => {
    const implPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/privacy/service/impl/SupportPrivacyLifecycleServiceImpl.java');
    assert.ok(fs.existsSync(implPath));
    const implContent = fs.readFileSync(implPath, 'utf8');

    // Legal hold precedence invariant
    assert.ok(implContent.includes('findActiveHoldsForSubject'));
    assert.ok(implContent.includes('Processing blocked by active Legal Hold'));

    // Auditor zero-mutation guard
    assert.ok(implContent.includes('assertNotAuditor'));
    assert.ok(implContent.includes('Auditor Zero-Mutation Guard: Auditor accounts cannot mutate'));

    // Dry-run non-destructive guarantee
    assert.ok(implContent.includes('isDryRun'));
    assert.ok(implContent.includes('No records modified'));

    // SHA-256 token hashing
    assert.ok(implContent.includes('MessageDigest.getInstance("SHA-256")'));

    // Immutable audit logging
    assert.ok(implContent.includes('recordAuditEvent'));
});

test('AC-21 to AC-25: Security Evaluator Hardening & Spring Security Integration', () => {
    const evaluatorPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    assert.ok(fs.existsSync(evaluatorPath));
    const evalContent = fs.readFileSync(evaluatorPath, 'utf8');

    assert.ok(evalContent.includes('canSubmitPrivacyRequest'));
    assert.ok(evalContent.includes('canViewPrivacyRequests'));
    assert.ok(evalContent.includes('canManagePrivacyRequests'));
    assert.ok(evalContent.includes('canManageRetentionPolicies'));
    assert.ok(evalContent.includes('canExecuteRetentionActions'));
    assert.ok(evalContent.includes('canManageLegalHolds'));
    assert.ok(evalContent.includes('canViewPrivacyAuditEvents'));

    // Auditor zero-mutation check in evaluator
    assert.ok(evalContent.includes('if (isAuditorPrincipal(principal)) return false; // Auditor Zero-Mutation Guard'));

    // SecurityConfig matching
    const configPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');
    const configContent = fs.readFileSync(configPath, 'utf8');
    assert.ok(configContent.includes('/api/v1/support/privacy/**'));
});

test('AC-26 to AC-30: REST Controller & Endpoint Specifications', () => {
    const controllerPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/privacy/controller/SupportPrivacyLifecycleController.java');
    assert.ok(fs.existsSync(controllerPath));
    const cContent = fs.readFileSync(controllerPath, 'utf8');

    assert.ok(cContent.includes('@RequestMapping("/api/v1/support/privacy")'));
    assert.ok(cContent.includes('@PostMapping("/requests")'));
    assert.ok(cContent.includes('@GetMapping("/requests")'));
    assert.ok(cContent.includes('@GetMapping("/requests/{requestId}")'));
    assert.ok(cContent.includes('@PostMapping("/requests/{requestId}/verify-identity")'));
    assert.ok(cContent.includes('@PostMapping("/requests/{requestId}/review")'));
    assert.ok(cContent.includes('@PostMapping("/requests/{requestId}/process")'));
    assert.ok(cContent.includes('@GetMapping("/discovery")'));
    assert.ok(cContent.includes('@GetMapping("/policies")'));
    assert.ok(cContent.includes('@PostMapping("/policies")'));
    assert.ok(cContent.includes('@PostMapping("/policies/{policyId}/evaluate")'));
    assert.ok(cContent.includes('@PostMapping("/policies/{policyId}/execute")'));
    assert.ok(cContent.includes('@GetMapping("/holds")'));
    assert.ok(cContent.includes('@PostMapping("/holds")'));
    assert.ok(cContent.includes('@PostMapping("/holds/{holdId}/release")'));
    assert.ok(cContent.includes('@GetMapping("/events")'));
    assert.ok(cContent.includes('@GetMapping("/catalog")'));
});

test('AC-31 to AC-35: Frontend Administrative Workspace & Real API Client', () => {
    const feDir = path.join(REPO_ROOT, 'frontend/app/support-privacy');
    assert.ok(fs.existsSync(path.join(feDir, 'index.html')));
    assert.ok(fs.existsSync(path.join(feDir, 'support-privacy.html')));
    assert.ok(fs.existsSync(path.join(feDir, 'support-privacy.css')));
    assert.ok(fs.existsSync(path.join(feDir, 'support-privacy.api.js')));
    assert.ok(fs.existsSync(path.join(feDir, 'support-privacy.js')));

    const apiContent = fs.readFileSync(path.join(feDir, 'support-privacy.api.js'), 'utf8');
    assert.ok(apiContent.includes('/api/v1/support/privacy'));
    assert.ok(apiContent.includes('createPrivacyRequest'));
    assert.ok(apiContent.includes('verifyIdentity'));
    assert.ok(apiContent.includes('reviewPrivacyRequest'));
    assert.ok(apiContent.includes('processPrivacyRequest'));
    assert.ok(apiContent.includes('evaluateRetentionPolicy'));
    assert.ok(apiContent.includes('executeRetentionPolicy'));
    assert.ok(apiContent.includes('createLegalHold'));
    assert.ok(apiContent.includes('releaseLegalHold'));

    const htmlContent = fs.readFileSync(path.join(feDir, 'support-privacy.html'), 'utf8');
    assert.ok(htmlContent.includes('Module 102'));
    assert.ok(htmlContent.includes('tab-requests'));
    assert.ok(htmlContent.includes('tab-retention'));
    assert.ok(htmlContent.includes('tab-holds'));
    assert.ok(htmlContent.includes('tab-discovery'));
    assert.ok(htmlContent.includes('tab-audit'));
    assert.ok(htmlContent.includes('modalNewRequest'));
    assert.ok(htmlContent.includes('modalReviewRequest'));
    assert.ok(htmlContent.includes('modalNewHold'));
    assert.ok(htmlContent.includes('modalReleaseHold'));
});
