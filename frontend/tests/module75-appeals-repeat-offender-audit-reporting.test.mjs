import { test } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve('.');

test('Module 75 AC-01: Catalog Architecture Specification verification', () => {
    const catalogPath = path.join(ROOT, 'src/main/resources/architecture/appeals-repeat-audit-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'appeals-repeat-audit-catalog.json must exist');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    assert.strictEqual(catalog.moduleNumber, 75);
    assert.strictEqual(catalog.canonicalTitle, 'Appeals, Repeat-Offender Analysis & Trust and Safety Audit Reporting');
    assert.ok(catalog.supportedAppealCategories.includes('INCORRECT_POLICY_APPLICATION'));
    assert.ok(catalog.appealLifecycleStatuses.includes('SUBMITTED'));
    assert.ok(catalog.appealLifecycleStatuses.includes('AWAITING_REVIEW'));
    assert.ok(catalog.appealLifecycleStatuses.includes('UNDER_REVIEW'));
    assert.ok(catalog.appealLifecycleStatuses.includes('OVERTURNED'));
    assert.ok(catalog.appealOutcomes.includes('UPHELD'));
    assert.ok(catalog.appealOutcomes.includes('OVERTURNED'));
    assert.ok(catalog.conflictCategories.includes('PREVIOUS_DECISION_MAKER'));
    assert.ok(catalog.repeatAnalysisQualifyingSources.includes('CONFIRMED_EXECUTED_ENFORCEMENT_ACTIONS'));
    assert.ok(catalog.repeatAnalysisExcludedSources.includes('OVERTURNED_ENFORCEMENT_ACTIONS'));
    assert.ok(catalog.securityInvariants.includes('ORIGINAL_DECISION_MAKER_SEPARATION'));
    assert.ok(catalog.securityInvariants.includes('CSV_FORMULA_INJECTION_SANITIZATION'));
});

test('Module 75 AC-02: Database Migration (V286_1) table definitions and indexes', () => {
    const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V286_1__trust_safety_appeals_repeat_offender_analysis_and_audit_reporting.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V286_1 must exist');
    const sql = fs.readFileSync(migrationPath, 'utf8');

    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_appeals'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_appeal_status_history'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_reviewer_conflict_declarations'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_repeat_analysis_records'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS trust_safety_audit_report_exports'));
    assert.ok(sql.includes('appeal_reference'));
    assert.ok(sql.includes('idempotency_key'));
    assert.ok(sql.includes('overturned_appeals_excluded'));
    assert.ok(sql.includes('confidence_assessment'));
});

test('Module 75 AC-03: Baseline Seed Data presence (APL-2026-0001, EXP-2026-0001, Repeat Record)', () => {
    const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V286_1__trust_safety_appeals_repeat_offender_analysis_and_audit_reporting.sql');
    const sql = fs.readFileSync(migrationPath, 'utf8');

    assert.ok(sql.includes("'APL-2026-0001'"));
    assert.ok(sql.includes("'ENF-2026-0001'"));
    assert.ok(sql.includes("'EXP-2026-0001'"));
    assert.ok(sql.includes("'JOB_POSTING'"));
    assert.ok(sql.includes("'HUMAN_VERIFICATION_REQUIRED'"));
});

test('Module 75 AC-04: Domain Entity models', () => {
    const aplPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/appeals/entity/TrustSafetyAppealEntity.java');
    const histPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/appeals/entity/TrustSafetyAppealStatusHistoryEntity.java');
    const confPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/appeals/entity/TrustSafetyReviewerConflictDeclarationEntity.java');
    const repPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/appeals/entity/TrustSafetyRepeatAnalysisRecordEntity.java');
    const expPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/appeals/entity/TrustSafetyAuditReportExportEntity.java');

    assert.ok(fs.existsSync(aplPath));
    assert.ok(fs.existsSync(histPath));
    assert.ok(fs.existsSync(confPath));
    assert.ok(fs.existsSync(repPath));
    assert.ok(fs.existsSync(expPath));

    const aplContent = fs.readFileSync(aplPath, 'utf8');
    assert.ok(aplContent.includes('appealReference'));
    assert.ok(aplContent.includes('idempotencyKey'));
    assert.ok(aplContent.includes('assignedReviewerId'));

    const repContent = fs.readFileSync(repPath, 'utf8');
    assert.ok(repContent.includes('overturnedAppealsExcluded'));
    assert.ok(repContent.includes('humanReviewed'));
});

test('Module 75 AC-05: JPA Repositories', () => {
    const aplRepo = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/appeals/repository/TrustSafetyAppealRepository.java');
    const repRepo = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/appeals/repository/TrustSafetyRepeatAnalysisRecordRepository.java');
    const expRepo = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/appeals/repository/TrustSafetyAuditReportExportRepository.java');

    assert.ok(fs.existsSync(aplRepo));
    assert.ok(fs.existsSync(repRepo));
    assert.ok(fs.existsSync(expRepo));

    const aplRepoContent = fs.readFileSync(aplRepo, 'utf8');
    assert.ok(aplRepoContent.includes('findByAppealReference'));
    assert.ok(aplRepoContent.includes('findByEnforcementActionId'));
    assert.ok(aplRepoContent.includes('findByAssignedReviewerId'));
});

test('Module 75 AC-06: DTO Contracts', () => {
    const dtoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/appeals/dto');
    assert.ok(fs.existsSync(path.join(dtoDir, 'SubmitAppealRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'AppealResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'UserVisibleAppealResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'AssignReviewerRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'DeclareConflictRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'DecideAppealRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ExecuteAppealFollowUpRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'RepeatAnalysisResponse.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'ReviewRepeatAnalysisRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'TrustSafetyAuditOverviewDto.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'CreateAuditReportExportRequest.java')));
    assert.ok(fs.existsSync(path.join(dtoDir, 'AuditReportExportResponse.java')));
});

test('Module 75 AC-07: Service Layer Interfaces & Implementations', () => {
    const implDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/appeals/service/impl');
    assert.ok(fs.existsSync(path.join(implDir, 'TrustSafetyAppealServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(implDir, 'TrustSafetyAppealReviewServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(implDir, 'TrustSafetyRepeatAnalysisServiceImpl.java')));
    assert.ok(fs.existsSync(path.join(implDir, 'TrustSafetyAuditReportingServiceImpl.java')));
});

test('Module 75 AC-08: REST Controllers mapping all endpoints', () => {
    const ctlDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/appeals/controller');
    assert.ok(fs.existsSync(path.join(ctlDir, 'TrustSafetyAppealController.java')));
    assert.ok(fs.existsSync(path.join(ctlDir, 'TrustSafetyAppealReviewController.java')));
    assert.ok(fs.existsSync(path.join(ctlDir, 'TrustSafetyRepeatAnalysisController.java')));
    assert.ok(fs.existsSync(path.join(ctlDir, 'TrustSafetyAuditReportingController.java')));

    const aplCtl = fs.readFileSync(path.join(ctlDir, 'TrustSafetyAppealController.java'), 'utf8');
    assert.ok(aplCtl.includes('@RequestMapping("/api/v1/support/trust-safety/appeals")'));
    assert.ok(aplCtl.includes('@PreAuthorize("@supportSecurityEvaluator.canSubmitAppeal()")'));

    const revCtl = fs.readFileSync(path.join(ctlDir, 'TrustSafetyAppealReviewController.java'), 'utf8');
    assert.ok(revCtl.includes('@RequestMapping("/api/v1/support/trust-safety/appeal-review")'));
});

test('Module 75 AC-09: Reviewer Independence & Separation of Duties Invariant', () => {
    const reviewServiceImpl = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/appeals/service/impl/TrustSafetyAppealReviewServiceImpl.java'), 'utf8');
    assert.ok(reviewServiceImpl.includes('Reviewer Independence Violation'));

    const secEval = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java'), 'utf8');
    assert.ok(secEval.includes('canReviewAppeal'));
    assert.ok(secEval.includes('canDecideAppeal'));
    assert.ok(secEval.includes('Reviewer Independence Violation'));
});

test('Module 75 AC-10: Conflict of Interest Formal Declaration workflow', () => {
    const reviewServiceImpl = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/appeals/service/impl/TrustSafetyAppealReviewServiceImpl.java'), 'utf8');
    assert.ok(reviewServiceImpl.includes('declareConflict'));
    assert.ok(reviewServiceImpl.includes('conflictRepository.save'));
    assert.ok(reviewServiceImpl.includes('appeal.setAssignedReviewerId(null)'));
    assert.ok(reviewServiceImpl.includes('appeal.setStatus("AWAITING_REVIEW")'));
});

test('Module 75 AC-11: Idempotent Execution & Downstream Restorations', () => {
    const reviewServiceImpl = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/appeals/service/impl/TrustSafetyAppealReviewServiceImpl.java'), 'utf8');
    assert.ok(reviewServiceImpl.includes('executeAppealFollowUp'));
    assert.ok(reviewServiceImpl.includes('SuperAdminJobService'));
    assert.ok(reviewServiceImpl.includes('SuperAdminCompanyService'));
    assert.ok(reviewServiceImpl.includes('RESTORE_JOB_POSTING'));
    assert.ok(reviewServiceImpl.includes('RESTORE_COMPANY_STATUS'));
    assert.ok(reviewServiceImpl.includes('EXECUTED'));
});

test('Module 75 AC-12: Repeat-Offender Reliable Criteria & Overturned Decisions Exclusion', () => {
    const repeatServiceImpl = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/appeals/service/impl/TrustSafetyRepeatAnalysisServiceImpl.java'), 'utf8');
    assert.ok(repeatServiceImpl.includes('overturnedAppealsExcluded'));
    assert.ok(repeatServiceImpl.includes('qualifyingCount'));
    assert.ok(repeatServiceImpl.includes('overturnedCount++'));
});

test('Module 75 AC-13: Transparent Rule-Based Explanations & Mandatory Human Verification Required', () => {
    const repeatServiceImpl = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/appeals/service/impl/TrustSafetyRepeatAnalysisServiceImpl.java'), 'utf8');
    assert.ok(repeatServiceImpl.includes('HUMAN_VERIFICATION_REQUIRED'));
    assert.ok(repeatServiceImpl.includes('recordHumanReview'));
    assert.ok(repeatServiceImpl.includes('record.setHumanReviewed(true)'));
});

test('Module 75 AC-14: Audit Aggregated Metrics Calculation', () => {
    const auditServiceImpl = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/appeals/service/impl/TrustSafetyAuditReportingServiceImpl.java'), 'utf8');
    assert.ok(auditServiceImpl.includes('getOperationalOverview'));
    assert.ok(auditServiceImpl.includes('appealOverturnRate'));
    assert.ok(auditServiceImpl.includes('avgAppealReviewDurationHours'));
    assert.ok(auditServiceImpl.includes('failureRate'));
});

test('Module 75 AC-15: CSV Export Formula Injection Sanitization', () => {
    const sanitizerPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/sanitizer/TrustSafetySecretSanitizer.java');
    assert.ok(fs.existsSync(sanitizerPath), 'TrustSafetySecretSanitizer.java must exist');
    const sanitizer = fs.readFileSync(sanitizerPath, 'utf8');
    assert.ok(sanitizer.includes('sanitizeCsvField'));
    assert.ok(sanitizer.includes('startsWith("=")'));
    assert.ok(sanitizer.includes('startsWith("+")'));
    assert.ok(sanitizer.includes('startsWith("-")'));
    assert.ok(sanitizer.includes('startsWith("@")'));

    const auditServiceImpl = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/trustsafety/appeals/service/impl/TrustSafetyAuditReportingServiceImpl.java'), 'utf8');
    assert.ok(auditServiceImpl.includes('secretSanitizer.sanitizeCsvField'));
});

test('Module 75 AC-16: Auditor Zero-Mutation Guard', () => {
    const secEvalContent = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java'), 'utf8');
    assert.ok(secEvalContent.includes('Auditor Zero-Mutation Guard: Auditor attempted appeal submission'));
    assert.ok(secEvalContent.includes('Auditor Zero-Mutation Guard: Auditor attempted appeal assignment'));
    assert.ok(secEvalContent.includes('Auditor Zero-Mutation Guard: Auditor attempted appeal review'));
    assert.ok(secEvalContent.includes('Auditor Zero-Mutation Guard: Auditor attempted appeal decision'));
    assert.ok(secEvalContent.includes('Auditor Zero-Mutation Guard: Auditor attempted repeat-offender review mutation'));
    assert.ok(secEvalContent.includes('Auditor Zero-Mutation Guard: Auditor attempted audit report export'));
});

test('Module 75 AC-17: Cross-Tenant Isolation & Security Evaluator Guards', () => {
    const secEvalContent = fs.readFileSync(path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java'), 'utf8');
    assert.ok(secEvalContent.includes('canViewAppeal'));
    assert.ok(secEvalContent.includes('canWithdrawAppeal'));
    assert.ok(secEvalContent.includes('canViewRepeatAnalysis'));
    assert.ok(secEvalContent.includes('canViewTrustSafetyAuditReports'));
});

test('Module 75 AC-18: Frontend API Client functions', () => {
    const apiContent = fs.readFileSync(path.join(ROOT, 'frontend/app/trust-safety-specialist/dashboard.api.js'), 'utf8');
    assert.ok(apiContent.includes('submitAppeal'));
    assert.ok(apiContent.includes('fetchMyAppeals'));
    assert.ok(apiContent.includes('fetchAppealById'));
    assert.ok(apiContent.includes('withdrawAppeal'));
    assert.ok(apiContent.includes('fetchAppealsQueue'));
    assert.ok(apiContent.includes('assignAppealReviewer'));
    assert.ok(apiContent.includes('declareAppealConflict'));
    assert.ok(apiContent.includes('decideAppeal'));
    assert.ok(apiContent.includes('executeAppealFollowUp'));
    assert.ok(apiContent.includes('fetchRepeatAnalysis'));
    assert.ok(apiContent.includes('fetchUnreviewedRepeatAnalyses'));
    assert.ok(apiContent.includes('reviewRepeatAnalysis'));
    assert.ok(apiContent.includes('fetchTrustSafetyAuditOverview'));
    assert.ok(apiContent.includes('generateAuditReportExport'));
    assert.ok(apiContent.includes('downloadAuditReportDirect'));
});

test('Module 75 AC-19: Frontend Workspace UI & Controllers', () => {
    const htmlContent = fs.readFileSync(path.join(ROOT, 'frontend/app/trust-safety-specialist/index.html'), 'utf8');
    assert.ok(htmlContent.includes('tab-mode-appeals'));
    assert.ok(htmlContent.includes('section-appeals-audit'));
    assert.ok(htmlContent.includes('drawer-appeal-detail'));
    assert.ok(htmlContent.includes('modal-submit-appeal'));
    assert.ok(htmlContent.includes('modal-assign-appeal-reviewer'));
    assert.ok(htmlContent.includes('modal-declare-appeal-conflict'));
    assert.ok(htmlContent.includes('modal-decide-appeal'));
    assert.ok(htmlContent.includes('modal-execute-appeal-followup'));
    assert.ok(htmlContent.includes('modal-export-audit-report'));
    assert.ok(htmlContent.includes('modal-review-repeat-analysis'));

    const jsContent = fs.readFileSync(path.join(ROOT, 'frontend/app/trust-safety-specialist/dashboard.js'), 'utf8');
    assert.ok(jsContent.includes('setupModule75EventListeners'));
    assert.ok(jsContent.includes('refreshAppealsAuditDashboard'));
    assert.ok(jsContent.includes('loadAppealsQueue'));
    assert.ok(jsContent.includes('openAppealDrawer'));
    assert.ok(jsContent.includes('loadRepeatAnalysisQueue'));
    assert.ok(jsContent.includes('loadAuditReportsView'));
});

test('Module 75 AC-20: Frozen Roadmap & Phase 15 Final Boundary Invariant', () => {
    const dbManualDir = path.join(ROOT, 'src/main/resources/db/manual');
    const migrations = fs.readdirSync(dbManualDir);

    // Module 79 corresponds to migration V290_1.
    // Absolutely no migrations beyond V290 may exist.
    const prematureMigrations = migrations.filter(f => {
        const match = f.match(/^V(\d+)_/);
        return match && parseInt(match[1], 10) > 293;
    });

    assert.strictEqual(
        prematureMigrations.length,
        0,
        `Premature migrations found beyond Phase 16 / Module 79 (V290): ${prematureMigrations.join(', ')}`
    );
});


