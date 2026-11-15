import { test } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve('.');

test('Module 74 AC-01: Catalog Architecture Specification verification', () => {
    const catalogPath = path.join(ROOT, 'src/main/resources/architecture/evidence-enforcement-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'evidence-enforcement-catalog.json must exist');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    assert.strictEqual(catalog.module, '74');
    assert.strictEqual(catalog.canonicalTitle, 'Investigation Evidence, Confidentiality Controls & Authorized Enforcement');
    assert.ok(catalog.evidenceTypes.includes('COMMUNICATION_RECORD'));
    assert.ok(catalog.evidenceTypes.includes('USER_PROFILE_SNAPSHOT'));
    assert.ok(catalog.evidenceTypes.includes('JOB_POSTING_SNAPSHOT'));
    assert.ok(catalog.sourceTypes.includes('USER_SUBMITTED'));
    assert.ok(catalog.sourceTypes.includes('PLATFORM_RECORD'));
    assert.ok(catalog.sensitivityLevels.includes('STANDARD_INTERNAL'));
    assert.ok(catalog.sensitivityLevels.includes('CONFIDENTIAL'));
    assert.ok(catalog.sensitivityLevels.includes('HIGHLY_RESTRICTED'));
    assert.ok(catalog.enforcementActionTypes.includes('REMOVE_JOB_POSTING'));
    assert.ok(catalog.enforcementActionTypes.includes('RESTRICT_COMPANY_POSTING'));
    assert.strictEqual(catalog.securityInvariants.separationOfDuties, true);
    assert.strictEqual(catalog.securityInvariants.cryptographicContentIntegrity, true);
});

test('Module 74 AC-02: Database Migration (V285_1) table definitions and indexes', () => {
    const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V285_1__investigation_evidence_confidentiality_controls_and_authorized_enforcement.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V285_1 must exist');
    const sql = fs.readFileSync(migrationPath, 'utf8');

    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_evidence_items'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_evidence_integrity_logs'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_evidence_handling_history'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_access_grants'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_enforcement_actions'));
    assert.ok(sql.includes('sha256_digest'));
    assert.ok(sql.includes('idempotency_key'));
});

test('Module 74 AC-03: Baseline Seed Data presence (EVD-2026-0001, GRNT-2026-0001, ENF-2026-0001)', () => {
    const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V285_1__investigation_evidence_confidentiality_controls_and_authorized_enforcement.sql');
    const sql = fs.readFileSync(migrationPath, 'utf8');

    assert.ok(sql.includes("'EVD-2026-0001'"));
    assert.ok(sql.includes("'GRNT-2026-0001'"));
    assert.ok(sql.includes("'ENF-2026-0001'"));
    assert.ok(sql.includes("'TSI-2026-0001'"));
    assert.ok(sql.includes("'REMOVE_JOB_POSTING'"));
});

test('Module 74 AC-04: Domain Entity models', () => {
    const itemPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/entity/TrustSafetyEvidenceItemEntity.java');
    const logPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/entity/TrustSafetyEvidenceIntegrityLogEntity.java');
    const histPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/entity/TrustSafetyEvidenceHandlingHistoryEntity.java');
    const grantPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/entity/TrustSafetyAccessGrantEntity.java');
    const enfPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/entity/TrustSafetyEnforcementActionEntity.java');

    assert.ok(fs.existsSync(itemPath));
    assert.ok(fs.existsSync(logPath));
    assert.ok(fs.existsSync(histPath));
    assert.ok(fs.existsSync(grantPath));
    assert.ok(fs.existsSync(enfPath));

    const itemContent = fs.readFileSync(itemPath, 'utf8');
    assert.ok(itemContent.includes('sha256Digest'));
    assert.ok(itemContent.includes('sensitivityLevel'));
    assert.ok(itemContent.includes('storageKey'));

    const enfContent = fs.readFileSync(enfPath, 'utf8');
    assert.ok(enfContent.includes('idempotencyKey'));
    assert.ok(enfContent.includes('executionOutcome'));
});

test('Module 74 AC-05: JPA Repositories', () => {
    const itemRepoPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/repository/TrustSafetyEvidenceItemRepository.java');
    const grantRepoPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/repository/TrustSafetyAccessGrantRepository.java');
    const enfRepoPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/repository/TrustSafetyEnforcementActionRepository.java');

    assert.ok(fs.existsSync(itemRepoPath));
    assert.ok(fs.existsSync(grantRepoPath));
    assert.ok(fs.existsSync(enfRepoPath));

    const itemRepo = fs.readFileSync(itemRepoPath, 'utf8');
    assert.ok(itemRepo.includes('findByEvidenceReference'));
    assert.ok(itemRepo.includes('findByInvestigationId'));
});

test('Module 74 AC-06: DTO Contracts', () => {
    const dtoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'RegisterEvidenceRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'EvidenceItemResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'IntegrityVerificationResultResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreateAccessGrantRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'AccessGrantResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreateEnforcementRecommendationRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ReviewEnforcementRecommendationRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ExecuteEnforcementActionRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'EnforcementActionResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'EvidenceDashboardStatsDto.java')));
});

test('Module 74 AC-07: Service Layer Interfaces & Implementations', () => {
    const implDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/service/impl');
    assert.ok(fs.existsSync(path.join(implDir, 'InvestigationEvidenceServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(implDir, 'EvidenceIntegrityServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(implDir, 'ConfidentialityAccessServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(implDir, 'AuthorizedEnforcementServiceImpl.java')));
});

test('Module 74 AC-08: REST Controllers mapping all endpoints', () => {
    const ctlDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/controller');
    assert.ok(fs.existsSync(path.join(ctlDir, 'InvestigationEvidenceController.java')));
    assert.ok(fs.existsSync(path.join(ctlDir, 'EvidenceIntegrityController.java')));
    assert.ok(fs.existsSync(path.join(ctlDir, 'ConfidentialityAccessController.java')));
    assert.ok(fs.existsSync(path.join(ctlDir, 'AuthorizedEnforcementController.java')));

    const evdCtl = fs.readFileSync(path.join(ctlDir, 'InvestigationEvidenceController.java'), 'utf8');
    assert.ok(evdCtl.includes('@RequestMapping("/api/v1/support/trust-safety/evidence")'));
    assert.ok(evdCtl.includes('@PreAuthorize("@supportSecurityEvaluator.canRegisterEvidence()")'));
});

test('Module 74 AC-09: Cryptographic Digest & Integrity Verification', () => {
    const serviceContent = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/service/impl/EvidenceIntegrityServiceImpl.java'), 'utf8');
    assert.ok(serviceContent.includes('MessageDigest.getInstance("SHA-256")'));
    assert.ok(serviceContent.includes('expectedDigest.equalsIgnoreCase(computedDigest)'));
    assert.ok(serviceContent.includes('INTEGRITY_MISMATCH'));
});

test('Module 74 AC-10: Separation of Duties Invariant', () => {
    const enfServiceContent = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/service/impl/AuthorizedEnforcementServiceImpl.java'), 'utf8');
    assert.ok(enfServiceContent.includes('canReviewEnforcementRecommendation'));

    const secEvalContent = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java'), 'utf8');
    assert.ok(secEvalContent.includes('canReviewEnforcementRecommendation'));
    assert.ok(secEvalContent.includes('Separation of Duties violation: requester {} attempted self-approval of enforcement recommendation'));
});

test('Module 74 AC-11: Evidence Non-Presumption Invariant', () => {
    const mapContent = fs.readFileSync(path.join(ROOT, 'docs/audits/module74-implementation-map.md'), 'utf8');
    assert.ok(mapContent.includes('Evidence Non-Presumption Invariant'));
    assert.ok(mapContent.includes('Registration of evidence does not constitute proof of an allegation'));
});

test('Module 74 AC-12: SuperAdmin Moderation Integration (Job & Company hooks)', () => {
    const enfServiceContent = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/service/impl/AuthorizedEnforcementServiceImpl.java'), 'utf8');
    assert.ok(enfServiceContent.includes('SuperAdminJobService'));
    assert.ok(enfServiceContent.includes('SuperAdminCompanyService'));
    assert.ok(enfServiceContent.includes('jobService.deleteJob'));
});

test('Module 74 AC-13: Scoped Access Grants & Revocation', () => {
    const grantServiceContent = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/evidence/service/impl/ConfidentialityAccessServiceImpl.java'), 'utf8');
    assert.ok(grantServiceContent.includes('createAccessGrant'));
    assert.ok(grantServiceContent.includes('revokeAccessGrant'));
    assert.ok(grantServiceContent.includes('hasActiveGrant'));
    assert.ok(grantServiceContent.includes('Self-grant prevention'));
});

test('Module 74 AC-14: Auditor Zero-Mutation Guard', () => {
    const secEvalContent = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java'), 'utf8');
    assert.ok(secEvalContent.includes('Auditor Zero-Mutation Guard: Auditor attempted evidence registration'));
    assert.ok(secEvalContent.includes('Auditor Zero-Mutation Guard: Auditor attempted enforcement recommendation creation'));
    assert.ok(secEvalContent.includes('Auditor Zero-Mutation Guard: Auditor attempted enforcement recommendation review'));
    assert.ok(secEvalContent.includes('Auditor Zero-Mutation Guard: Auditor attempted enforcement action execution'));
});

test('Module 74 AC-15: Cross-Tenant Isolation', () => {
    const secEvalContent = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java'), 'utf8');
    assert.ok(secEvalContent.includes('isRestrictedFromTrustSafety(principal)'));
    assert.ok(secEvalContent.includes('canViewEvidence'));
});

test('Module 74 AC-16: Frontend API Client functions', () => {
    const apiContent = fs.readFileSync(path.join(ROOT, 'frontend/app/trust-safety-specialist/dashboard.api.js'), 'utf8');
    assert.ok(apiContent.includes('registerInvestigationEvidence'));
    assert.ok(apiContent.includes('fetchInvestigationEvidence'));
    assert.ok(apiContent.includes('verifyEvidenceIntegrity'));
    assert.ok(apiContent.includes('createInvestigationAccessGrant'));
    assert.ok(apiContent.includes('createEnforcementRecommendation'));
    assert.ok(apiContent.includes('executeEnforcementAction'));
});

test('Module 74 AC-17: Frontend HTML Workspace integration', () => {
    const htmlContent = fs.readFileSync(path.join(ROOT, 'frontend/app/trust-safety-specialist/index.html'), 'utf8');
    assert.ok(htmlContent.includes('tab-mode-evidence'));
    assert.ok(htmlContent.includes('section-evidence-enforcement'));
    assert.ok(htmlContent.includes('drawer-evidence-detail'));
    assert.ok(htmlContent.includes('modal-register-evidence'));
    assert.ok(htmlContent.includes('modal-create-access-grant'));
    assert.ok(htmlContent.includes('modal-propose-enforcement'));
    assert.ok(htmlContent.includes('modal-review-execute-enforcement'));
});

test('Module 74 AC-18: Frontend JS Controller integration', () => {
    const jsContent = fs.readFileSync(path.join(ROOT, 'frontend/app/trust-safety-specialist/dashboard.js'), 'utf8');
    assert.ok(jsContent.includes('setupModule74EventListeners'));
    assert.ok(jsContent.includes('refreshEvidenceDashboard'));
    assert.ok(jsContent.includes('loadEvidenceQueue'));
    assert.ok(jsContent.includes('inspectEvidenceItem'));
    assert.ok(jsContent.includes('loadEnforcementQueue'));
    assert.ok(jsContent.includes('loadAccessGrantsQueue'));
});

test('Module 74 AC-19: JUnit 5 Test Suite exists', () => {
    const testPath = path.join(ROOT, 'src/test/java/com/hyrrapp/modules/support/trustsafety/InvestigationEvidenceEnforcementTest.java');
    assert.ok(fs.existsSync(testPath), 'InvestigationEvidenceEnforcementTest.java must exist');
});

test('Module 74 AC-20: Frozen Roadmap & Migration Boundary Invariant', () => {
    const dbManualDir = path.join(ROOT, 'src/main/resources/db/manual');
    const migrations = fs.readdirSync(dbManualDir);

    const prematureMigrations = migrations.filter(f => {
        const match = f.match(/^V(\d+)_/);
        return match && parseInt(match[1], 10) > 293;
    });

    assert.strictEqual(
        prematureMigrations.length,
        0,
        `Premature migrations found beyond Module 79 (V290): ${prematureMigrations.join(', ')}`
    );
});



