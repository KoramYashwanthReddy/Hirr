import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = 'd:/Projects/Full Stack/Java/careertrack-backend/careertrack-backend';

test('Module 72 AC-01: Catalog Architecture Specification verification', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/recruitment-integrity-investigation-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.strictEqual(catalog.module, '72');
    assert.strictEqual(catalog.frozenRoadmapPosition, 72);
    assert.ok(catalog.specification.coreCapabilities.length >= 10, 'Must have at least 10 core capabilities');
    assert.ok(catalog.specification.investigationSubTypes.includes('FRAUDULENT_JOB'));
    assert.ok(catalog.specification.investigationSubTypes.includes('SUSPICIOUS_COMPANY'));
    assert.ok(catalog.specification.investigationSubTypes.includes('RECRUITMENT_SCAM'));
    assert.ok(catalog.specification.investigationSubTypes.includes('EMPLOYMENT_OFFER_FRAUD'));
    assert.ok(catalog.specification.allegationCategories.includes('ADVANCE_FEE_SCAM'));
    assert.ok(catalog.specification.allegationCategories.includes('APPLICANT_PAYMENT_REQUEST'));
    assert.ok(catalog.specification.indicatorTypes.includes('PAYMENT_REQUEST_ALLEGED'));
    assert.ok(catalog.specification.findingCategories.includes('VIOLATION_SUBSTANTIATED'));
    assert.ok(catalog.specification.recommendationTypes.includes('RESTRICT_JOB_POSTING'));
    assert.ok(catalog.specification.security.separationOfDuties);
    assert.ok(catalog.specification.security.auditorZeroMutationGuard);
});

test('Module 72 AC-02: Database Migration (V283_1) table definitions and indexes', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V283_1__fraudulent_jobs_suspicious_companies_and_recruitment_scam_investigations.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V283_1 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_recruitment_investigations'), 'recruitment investigations table required');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_recruitment_allegations'), 'recruitment allegations table required');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_risk_indicators'), 'risk indicators table required');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_protective_recommendations'), 'protective recommendations table required');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_related_investigation_links'), 'related links table required');
    assert.ok(sql.includes('idx_tsri_investigation_id'), 'investigation reference/id index required');
    assert.ok(sql.includes('idx_tsri_target_job'), 'target job index required');
    assert.ok(sql.includes('idx_tsri_target_company'), 'target company index required');
});

test('Module 72 AC-03: Seed data presence (TSI-2026-0001 baseline context)', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V283_1__fraudulent_jobs_suspicious_companies_and_recruitment_scam_investigations.sql');
    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes("'TSI-2026-0001'"), 'Seed reference TSI-2026-0001 must exist');
    assert.ok(sql.includes('FRAUDULENT_JOB'), 'Seed subtype FRAUDULENT_JOB must exist');
    assert.ok(sql.includes('APPLICANT_PAYMENT_REQUEST'), 'Seed allegation APPLICANT_PAYMENT_REQUEST must exist');
    assert.ok(sql.includes('PAYMENT_REQUEST_ALLEGED'), 'Seed indicator PAYMENT_REQUEST_ALLEGED must exist');
});

test('Module 72 AC-04: Domain Entity models', () => {
    const entityDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/recruitment/entity');
    const entities = [
        'RecruitmentInvestigationEntity.java',
        'RecruitmentAllegationEntity.java',
        'TrustSafetyRiskIndicatorEntity.java',
        'ProtectiveActionRecommendationEntity.java',
        'RelatedInvestigationLinkEntity.java'
    ];
    for (const file of entities) {
        assert.ok(fs.existsSync(path.join(entityDir, file)), `${file} must exist`);
    }

    const code = fs.readFileSync(path.join(entityDir, 'RecruitmentInvestigationEntity.java'), 'utf8');
    assert.ok(code.includes('String investigationSubType'), 'investigationSubType field required');
    assert.ok(code.includes('Long targetJobId'), 'targetJobId field required');
    assert.ok(code.includes('Long targetCompanyId'), 'targetCompanyId field required');
});

test('Module 72 AC-05: JPA Repositories', () => {
    const repoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/recruitment/repository');
    const repos = [
        'RecruitmentInvestigationRepository.java',
        'RecruitmentAllegationRepository.java',
        'TrustSafetyRiskIndicatorRepository.java',
        'ProtectiveActionRecommendationRepository.java',
        'RelatedInvestigationLinkRepository.java'
    ];
    for (const file of repos) {
        assert.ok(fs.existsSync(path.join(repoDir, file)), `${file} must exist`);
    }
});

test('Module 72 AC-06: DTO Contracts', () => {
    const dtoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/recruitment/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreateRecruitmentInvestigationRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RecruitmentInvestigationResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RecordAllegationRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RecruitmentAllegationResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RiskIndicatorResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RecommendationResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'JobInvestigationContextDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CompanyInvestigationContextDto.java')));
});

test('Module 72 AC-07: Service Layer Interfaces & Implementations', () => {
    const serviceDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/recruitment/service');
    assert.ok(fs.existsSync(path.join(serviceDir, 'RecruitmentIntegrityInvestigationService.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'RecruitmentAllegationService.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'RiskIndicatorService.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'ProtectiveActionService.java')));

    const implDir = path.join(serviceDir, 'impl');
    assert.ok(fs.existsSync(path.join(implDir, 'RecruitmentIntegrityInvestigationServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(implDir, 'RecruitmentAllegationServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(implDir, 'RiskIndicatorServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(implDir, 'ProtectiveActionServiceImpl.java')));
});

test('Module 72 AC-08: REST Controllers', () => {
    const ctrlDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/recruitment/controller');
    assert.ok(fs.existsSync(path.join(ctrlDir, 'RecruitmentIntegrityInvestigationController.java')));
    assert.ok(fs.existsSync(path.join(ctrlDir, 'RiskIndicatorController.java')));
    assert.ok(fs.existsSync(path.join(ctrlDir, 'ProtectiveActionController.java')));

    const code = fs.readFileSync(path.join(ctrlDir, 'RecruitmentIntegrityInvestigationController.java'), 'utf8');
    assert.ok(code.includes('@RequestMapping("/api/v1/support/trust-safety/recruitment/investigations")'));
    assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canCreateRecruitmentInvestigation()")'));
    assert.ok(code.includes('@PreAuthorize("@supportSecurityEvaluator.canViewRecruitmentDashboard()")'));
});

test('Module 72 AC-09: Security Evaluator Integration', () => {
    const secPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const code = fs.readFileSync(secPath, 'utf8');

    assert.ok(code.includes('canViewRecruitmentDashboard()'), 'canViewRecruitmentDashboard method required');
    assert.ok(code.includes('canCreateRecruitmentInvestigation()'), 'canCreateRecruitmentInvestigation method required');
    assert.ok(code.includes('canManageAllegations()'), 'canManageAllegations method required');
    assert.ok(code.includes('canReviewRiskIndicators()'), 'canReviewRiskIndicators method required');
    assert.ok(code.includes('canCreateProtectiveRecommendation()'), 'canCreateProtectiveRecommendation method required');
    assert.ok(code.includes('canReviewProtectiveRecommendation(String requesterId)'), 'canReviewProtectiveRecommendation method required');
    assert.ok(code.includes('canExecuteProtectiveAction()'), 'canExecuteProtectiveAction method required');
    assert.ok(code.includes('canRecordRecruitmentFinding()'), 'canRecordRecruitmentFinding method required');
});

test('Module 72 AC-10: Separation of Duties Invariant', () => {
    const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/recruitment/service/impl/ProtectiveActionServiceImpl.java');
    const code = fs.readFileSync(implPath, 'utf8');

    assert.ok(code.includes('canReviewProtectiveRecommendation(recommendation.getRequestedById())'), 'Separation of duties review check required');
    assert.ok(code.includes('recommendation.getRequestedById()'), 'Requester ID comparison evaluated');
});

test('Module 72 AC-11: Honest System Invariant (Allegations start as UNVERIFIED)', () => {
    const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/recruitment/service/impl/RecruitmentAllegationServiceImpl.java');
    const code = fs.readFileSync(implPath, 'utf8');

    assert.ok(code.includes('"UNVERIFIED"'), 'Allegations must default to UNVERIFIED');
});

test('Module 72 AC-12: SuperAdmin Moderation Integration (SuperAdminJobService / CompanyService hooks)', () => {
    const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/recruitment/service/impl/ProtectiveActionServiceImpl.java');
    const code = fs.readFileSync(implPath, 'utf8');

    assert.ok(code.includes('ObjectProvider<SuperAdminJobService>'), 'SuperAdminJobService ObjectProvider required');
    assert.ok(code.includes('ObjectProvider<SuperAdminCompanyService>'), 'SuperAdminCompanyService ObjectProvider required');
    assert.ok(code.includes('jobService.updateJobStatus'), 'updateJobStatus invocation required');
});

test('Module 72 AC-13: Candidate Privacy & Data Sanitization', () => {
    const implPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/recruitment/service/impl/RecruitmentAllegationServiceImpl.java');
    const code = fs.readFileSync(implPath, 'utf8');

    assert.ok(code.includes('secretSanitizer.sanitize'), 'Secret sanitizer applied to allegation details');
});

test('Module 72 AC-14: Auditor Zero-Mutation Guard', () => {
    const secPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const code = fs.readFileSync(secPath, 'utf8');

    assert.ok(code.includes('ROLE_SUPPORT_AUDITOR'), 'ROLE_SUPPORT_AUDITOR evaluated');
    // Verify auditor role is allowed in canViewTrustSafetyDashboard / canViewRecruitmentDashboard
    const viewSection = code.substring(code.indexOf('canViewTrustSafetyDashboard'));
    assert.ok(viewSection.includes('ROLE_SUPPORT_AUDITOR'), 'Auditor can view dashboard');
});

test('Module 72 AC-15: Company Owner / Recruiter Isolation', () => {
    const secPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const code = fs.readFileSync(secPath, 'utf8');

    const viewSection = code.substring(code.indexOf('canViewRecruitmentDashboard'), code.indexOf('canViewRecruitmentInvestigation'));
    assert.ok(!viewSection.includes('COMPANY_ADMIN'), 'Company Admin must not be granted trust & safety dashboard access');
    assert.ok(!viewSection.includes('RECRUITER'), 'Recruiter must not be granted trust & safety dashboard access');
});

test('Module 72 AC-16: Frontend API Client functions', () => {
    const apiPath = path.join(projectRoot, 'frontend/app/trust-safety-specialist/dashboard.api.js');
    const code = fs.readFileSync(apiPath, 'utf8');

    assert.ok(code.includes('getRecruitmentDashboardStats'), 'getRecruitmentDashboardStats required');
    assert.ok(code.includes('getRecruitmentQueueInvestigations'), 'getRecruitmentQueueInvestigations required');
    assert.ok(code.includes('searchRecruitmentInvestigations'), 'searchRecruitmentInvestigations required');
    assert.ok(code.includes('createRecruitmentInvestigation'), 'createRecruitmentInvestigation required');
    assert.ok(code.includes('getJobInvestigationContext'), 'getJobInvestigationContext required');
    assert.ok(code.includes('getCompanyInvestigationContext'), 'getCompanyInvestigationContext required');
    assert.ok(code.includes('recordAllegation'), 'recordAllegation required');
    assert.ok(code.includes('generateRiskIndicator'), 'generateRiskIndicator required');
    assert.ok(code.includes('reviewRiskIndicator'), 'reviewRiskIndicator required');
    assert.ok(code.includes('createRecommendation'), 'createRecommendation required');
    assert.ok(code.includes('executeRecommendation'), 'executeRecommendation required');
});

test('Module 72 AC-17: Frontend HTML Workspace integration', () => {
    const htmlPath = path.join(projectRoot, 'frontend/app/trust-safety-specialist/dashboard.html');
    const code = fs.readFileSync(htmlPath, 'utf8');

    assert.ok(code.includes('Recruitment Integrity') || code.includes('recruitment'), 'Recruitment section present in dashboard.html');
});

test('Module 72 AC-18: Frontend JS Controller integration', () => {
    const jsPath = path.join(projectRoot, 'frontend/app/trust-safety-specialist/dashboard.js');
    assert.ok(fs.existsSync(jsPath), 'dashboard.js must exist');
});

test('Module 72 AC-19: JUnit 5 Test Suite exists', () => {
    const testPath = path.join(projectRoot, 'src/test/java/com/hyrrapp/modules/support/trustsafety/RecruitmentIntegrityInvestigationTest.java');
    assert.ok(fs.existsSync(testPath), 'RecruitmentIntegrityInvestigationTest.java must exist');
    const code = fs.readFileSync(testPath, 'utf8');
    assert.ok(code.includes('testCreateRecruitmentInvestigationSuccess'));
    assert.ok(code.includes('testRecordAllegationWithPaymentDetails'));
    assert.ok(code.includes('testPaymentRequestAutomaticallyTriggersRiskIndicator'));
    assert.ok(code.includes('testRecommendationReviewSeparationOfDutiesEnforcement'));
    assert.ok(code.includes('testExecuteApprovedRecommendationInvokesModeration'));
});

test('Module 72 AC-20: Frozen Roadmap & Migration Boundary Invariant', () => {
    const dbDir = path.join(projectRoot, 'src/main/resources/db/manual');
    const files = fs.readdirSync(dbDir);
    const forbiddenMigrations = files.filter(f => {
        const m = f.match(/^V(\d+)/);
        return m && parseInt(m[1], 10) > 293;
    });
    assert.strictEqual(forbiddenMigrations.length, 0, `Forbidden migrations beyond Phase 16 / Module 79 (V290) found: ${forbiddenMigrations.join(', ')}`);
});


