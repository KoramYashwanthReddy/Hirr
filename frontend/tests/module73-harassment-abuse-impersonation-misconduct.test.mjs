import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = 'd:/Projects/Full Stack/Java/careertrack-backend/careertrack-backend';

test('Module 73 AC-01: Catalog Architecture Specification verification', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/misconduct-reporting-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.strictEqual(catalog.module, '73');
    assert.strictEqual(catalog.frozenRoadmapPosition, 73);
    assert.ok(catalog.specification.coreCapabilities.length >= 10, 'Must have at least 10 core capabilities');
    assert.ok(catalog.specification.reportTypes.includes('HARASSMENT'));
    assert.ok(catalog.specification.reportTypes.includes('ABUSE'));
    assert.ok(catalog.specification.reportTypes.includes('IMPERSONATION'));
    assert.ok(catalog.specification.reportTypes.includes('MISCONDUCT'));
    assert.ok(catalog.specification.reportCategories.includes('HARASSING_RECRUITMENT_COMMUNICATION'));
    assert.ok(catalog.specification.reportCategories.includes('FAKE_RECRUITER_IDENTITY'));
    assert.ok(catalog.specification.urgencyIndicators.includes('CREDIBLE_THREAT_ALLEGED'));
    assert.ok(catalog.specification.urgencyIndicators.includes('SENSITIVE_INFO_HARVESTING'));
    assert.ok(catalog.specification.triageDecisions.includes('ACCEPT_FOR_REVIEW'));
    assert.ok(catalog.specification.recommendationTypes.includes('REFER_JOB_FOR_MODERATION'));
    assert.ok(catalog.specification.security.reporterIsolation);
    assert.ok(catalog.specification.security.separationOfDuties);
    assert.ok(catalog.specification.security.auditorZeroMutationGuard);
});

test('Module 73 AC-02: Database Migration (V284_1) table definitions and indexes', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V284_1__harassment_abuse_impersonation_and_misconduct_reporting.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V284_1 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_misconduct_reports'), 'misconduct reports table required');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_report_info_requests'), 'info requests table required');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_report_triage_decisions'), 'triage decisions table required');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_misconduct_recommendations'), 'misconduct recommendations table required');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_report_notes'), 'report notes table required');
    assert.ok(sql.includes('idx_tsmr_reference'), 'reference index required');
    assert.ok(sql.includes('idx_tsmr_reporter_id'), 'reporter index required');
    assert.ok(sql.includes('idx_tsmr_type_category'), 'type & category index required');
    assert.ok(sql.includes('idx_tsmr_target'), 'target index required');
});

test('Module 73 AC-03: Seed data presence (MCR-2026-0001 baseline context)', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V284_1__harassment_abuse_impersonation_and_misconduct_reporting.sql');
    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes("'MCR-2026-0001'"), 'Seed reference MCR-2026-0001 must exist');
    assert.ok(sql.includes('IMPERSONATION'), 'Seed type IMPERSONATION must exist');
    assert.ok(sql.includes('FAKE_RECRUITER_IDENTITY'), 'Seed category FAKE_RECRUITER_IDENTITY must exist');
    assert.ok(sql.includes('SENSITIVE_INFO_HARVESTING'), 'Seed indicator SENSITIVE_INFO_HARVESTING must exist');
});

test('Module 73 AC-04: Domain Entity models', () => {
    const entityDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/misconduct/entity');
    const entities = [
        'TrustSafetyMisconductReportEntity.java',
        'TrustSafetyReportInfoRequestEntity.java',
        'TrustSafetyReportTriageDecisionEntity.java',
        'TrustSafetyMisconductRecommendationEntity.java',
        'TrustSafetyReportNoteEntity.java'
    ];
    for (const file of entities) {
        assert.ok(fs.existsSync(path.join(entityDir, file)), `Entity ${file} must exist`);
    }
});

test('Module 73 AC-05: JPA Repositories', () => {
    const repoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/misconduct/repository');
    const repos = [
        'TrustSafetyMisconductReportRepository.java',
        'TrustSafetyReportInfoRequestRepository.java',
        'TrustSafetyReportTriageDecisionRepository.java',
        'TrustSafetyMisconductRecommendationRepository.java',
        'TrustSafetyReportNoteRepository.java'
    ];
    for (const file of repos) {
        assert.ok(fs.existsSync(path.join(repoDir, file)), `Repository ${file} must exist`);
    }
});

test('Module 73 AC-06: DTO Contracts', () => {
    const dtoDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/misconduct/dto');
    const dtos = [
        'SubmitMisconductReportRequest.java',
        'UserVisibleReportResponse.java',
        'MisconductReportTriageResponse.java',
        'RecordTriageDecisionRequest.java',
        'TriageDecisionResponse.java',
        'AssignReportRequest.java',
        'EscalateReportRequest.java',
        'LinkInvestigationRequest.java',
        'CloseReportRequest.java',
        'CreateReportInfoRequest.java',
        'RespondToInfoRequest.java',
        'ReportInfoRequestResponse.java',
        'CreateMisconductRecommendationRequest.java',
        'ReviewMisconductRecommendationRequest.java',
        'ExecuteMisconductRecommendationRequest.java',
        'MisconductRecommendationResponse.java',
        'AddReportNoteRequest.java',
        'ReportNoteResponse.java',
        'MisconductDashboardStatsDto.java'
    ];
    for (const file of dtos) {
        assert.ok(fs.existsSync(path.join(dtoDir, file)), `DTO ${file} must exist`);
    }
});

test('Module 73 AC-07: Service Layer Interfaces & Implementations', () => {
    const serviceDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/misconduct/service');
    assert.ok(fs.existsSync(path.join(serviceDir, 'MisconductReportService.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'MisconductTriageService.java')));
    assert.ok(fs.existsSync(path.join(serviceDir, 'MisconductRecommendationService.java')));

    const implDir = path.join(serviceDir, 'impl');
    assert.ok(fs.existsSync(path.join(implDir, 'MisconductReportServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(implDir, 'MisconductTriageServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(implDir, 'MisconductRecommendationServiceImpl.java')));
});

test('Module 73 AC-08: REST Controllers', () => {
    const ctrlDir = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/misconduct/controller');
    assert.ok(fs.existsSync(path.join(ctrlDir, 'MisconductReportSubmissionController.java')));
    assert.ok(fs.existsSync(path.join(ctrlDir, 'MisconductTriageController.java')));
    assert.ok(fs.existsSync(path.join(ctrlDir, 'MisconductRecommendationController.java')));

    const reportCtrl = fs.readFileSync(path.join(ctrlDir, 'MisconductReportSubmissionController.java'), 'utf8');
    assert.ok(reportCtrl.includes('/api/v1/support/trust-safety/reports'));

    const triageCtrl = fs.readFileSync(path.join(ctrlDir, 'MisconductTriageController.java'), 'utf8');
    assert.ok(triageCtrl.includes('/api/v1/support/trust-safety/report-triage'));

    const recCtrl = fs.readFileSync(path.join(ctrlDir, 'MisconductRecommendationController.java'), 'utf8');
    assert.ok(recCtrl.includes('/api/v1/support/trust-safety/report-recommendations'));
});

test('Module 73 AC-09: Security Evaluator Integration', () => {
    const secPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const code = fs.readFileSync(secPath, 'utf8');
    assert.ok(code.includes('canSubmitMisconductReport'));
    assert.ok(code.includes('canViewOwnMisconductReports'));
    assert.ok(code.includes('canViewMisconductReport'));
    assert.ok(code.includes('canTriageMisconductReport'));
    assert.ok(code.includes('canReviewMisconductRecommendation'));
    assert.ok(code.includes('canExecuteMisconductProtectiveAction'));
});

test('Module 73 AC-10: Separation of Duties Invariant', () => {
    const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/misconduct/service/impl/MisconductRecommendationServiceImpl.java');
    const code = fs.readFileSync(servicePath, 'utf8');
    assert.ok(code.includes('canReviewMisconductRecommendation(recommendation.getRequestedById())'));

    const secPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const secCode = fs.readFileSync(secPath, 'utf8');
    assert.ok(secCode.includes('requesterId.equalsIgnoreCase(String.valueOf(principal.getId()))'));
});

test('Module 73 AC-11: Honest System Invariant (Reports start as allegations)', () => {
    const entityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/misconduct/entity/TrustSafetyMisconductReportEntity.java');
    const code = fs.readFileSync(entityPath, 'utf8');
    assert.ok(code.includes('status = "SUBMITTED"'));
    assert.ok(code.includes('userVisibleStatus = "RECEIVED"'));
});

test('Module 73 AC-12: SuperAdmin Moderation Integration (Job & Company hooks)', () => {
    const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/misconduct/service/impl/MisconductRecommendationServiceImpl.java');
    const code = fs.readFileSync(servicePath, 'utf8');
    assert.ok(code.includes('jobServiceProvider'));
    assert.ok(code.includes('companyServiceProvider'));
    assert.ok(code.includes('updateJobStatus'));
    assert.ok(code.includes('updateCompanyStatus'));
});

test('Module 73 AC-13: Reporter Privacy & Data Sanitization', () => {
    const dtoPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/trustsafety/misconduct/dto/UserVisibleReportResponse.java');
    const code = fs.readFileSync(dtoPath, 'utf8');
    assert.ok(!code.includes('internalNotes'), 'Internal notes must never be present in user-visible DTO');
    assert.ok(!code.includes('urgencyRationale'), 'Internal urgency rationale must never be present in user-visible DTO');
    assert.ok(code.includes('safeClosureSummary'), 'Safe closure summary must be present');
});

test('Module 73 AC-14: Auditor Zero-Mutation Guard', () => {
    const secPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const code = fs.readFileSync(secPath, 'utf8');
    assert.ok(code.includes('Auditor attempted misconduct report triage'));
    assert.ok(code.includes('Auditor attempted misconduct recommendation review'));
    assert.ok(code.includes('Auditor attempted misconduct protective action execution'));
});

test('Module 73 AC-15: Company Owner / Recruiter Isolation', () => {
    const secPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const code = fs.readFileSync(secPath, 'utf8');
    assert.ok(code.includes('canViewMisconductReport'));
    assert.ok(code.includes('isRestrictedFromTrustSafety(principal)'));
});

test('Module 73 AC-16: Frontend API Client functions', () => {
    const apiPath = path.join(projectRoot, 'frontend/app/trust-safety-specialist/dashboard.api.js');
    const code = fs.readFileSync(apiPath, 'utf8');
    assert.ok(code.includes('submitMisconductReport'));
    assert.ok(code.includes('fetchMyReports'));
    assert.ok(code.includes('fetchMisconductDashboardStats'));
    assert.ok(code.includes('fetchMisconductQueue'));
    assert.ok(code.includes('fetchMisconductReportDetails'));
    assert.ok(code.includes('recordReportTriageDecision'));
    assert.ok(code.includes('createMisconductRecommendation'));
    assert.ok(code.includes('reviewMisconductRecommendation'));
    assert.ok(code.includes('executeMisconductRecommendation'));
});

test('Module 73 AC-17: Frontend HTML Workspace integration', () => {
    const htmlPath = path.join(projectRoot, 'frontend/app/trust-safety-specialist/dashboard.html');
    const html = fs.readFileSync(htmlPath, 'utf8');
    assert.ok(html.includes('id="tab-mode-misconduct"'));
    assert.ok(html.includes('id="section-misconduct-triage"'));
    assert.ok(html.includes('id="table-misconduct-reports"'));
    assert.ok(html.includes('id="drawer-misconduct-detail"'));
    assert.ok(html.includes('id="modal-submit-user-report"'));
    assert.ok(html.includes('id="modal-report-triage-decision"'));
    assert.ok(html.includes('id="drawer-my-reports"'));
});

test('Module 73 AC-18: Frontend JS Controller integration', () => {
    const jsPath = path.join(projectRoot, 'frontend/app/trust-safety-specialist/dashboard.js');
    const code = fs.readFileSync(jsPath, 'utf8');
    assert.ok(code.includes('setupModule73EventListeners'));
    assert.ok(code.includes('refreshMisconductDashboard'));
    assert.ok(code.includes('loadMisconductReports'));
    assert.ok(code.includes('inspectMisconductReport'));
    assert.ok(code.includes('loadMyReportsView'));
});

test('Module 73 AC-19: JUnit 5 Test Suite exists', () => {
    const testPath = path.join(projectRoot, 'src/test/java/com/hyrrapp/modules/support/trustsafety/MisconductReportingInvestigationTest.java');
    assert.ok(fs.existsSync(testPath), 'MisconductReportingInvestigationTest.java must exist');
    const code = fs.readFileSync(testPath, 'utf8');
    assert.ok(code.includes('testSubmitMisconductReportSuccess'));
    assert.ok(code.includes('testSubmitMisconductReportCredibleThreatUrgency'));
    assert.ok(code.includes('testSubmitMisconductReportSensitiveInfoHarvesting'));
    assert.ok(code.includes('testDuplicateDetectionRetention'));
    assert.ok(code.includes('testReporterIsolationCanViewOnlyOwnReports'));
    assert.ok(code.includes('testAuditorZeroMutationGuard'));
    assert.ok(code.includes('testRecordTriageDecision'));
    assert.ok(code.includes('testLinkInvestigationToModule71And72'));
    assert.ok(code.includes('testAdditionalInfoRequestAndResponseLifecycle'));
    assert.ok(code.includes('testProtectiveRecommendationSeparationOfDuties'));
});

test('Module 73 AC-20: Frozen Roadmap & Migration Boundary Invariant', () => {
    const dbDir = path.join(projectRoot, 'src/main/resources/db/manual');
    const files = fs.readdirSync(dbDir);
    const forbiddenMigrations = files.filter(f => {
        const m = f.match(/^V(\d+)/);
        return m && parseInt(m[1], 10) > 293;
    });
    assert.strictEqual(forbiddenMigrations.length, 0, `Forbidden migrations beyond Phase 16 / Module 79 (V290) found: ${forbiddenMigrations.join(', ')}`);
});



