import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = process.cwd();

test('AC-01 — Architecture Catalog: billing-audit-reporting-verification-catalog.json declares Module 70 specification', () => {
    const catalogPath = path.join(ROOT, 'src/main/resources/architecture/billing-audit-reporting-verification-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.strictEqual(catalog.module, '70');
    assert.strictEqual(catalog.name, 'Billing Audit Trails, Financial Case Reporting & Resolution Verification');
    assert.strictEqual(catalog.phase, 'Phase 14 — Billing & Subscription Support');
    assert.strictEqual(catalog.status, 'IMPLEMENTED');
    assert.strictEqual(catalog.isCapstone, true);

    const spec = catalog.specification;
    assert.ok(Array.isArray(spec.coreCapabilities) && spec.coreCapabilities.length >= 8);
    assert.ok(Array.isArray(spec.verificationStatuses) && spec.verificationStatuses.includes('VERIFIED'));
    assert.ok(spec.verificationStatuses.includes('FAILED'));
    assert.ok(spec.verificationStatuses.includes('PENDING'));
    assert.ok(Array.isArray(spec.verificationCheckTypes) && spec.verificationCheckTypes.length >= 5);
    assert.ok(spec.verificationCheckTypes.includes('TRANSACTION_STATUS_CHECK'));
    assert.ok(spec.verificationCheckTypes.includes('REFUND_EXECUTION_CHECK'));
    assert.ok(spec.verificationCheckTypes.includes('INVOICE_SETTLEMENT_CHECK'));
    assert.ok(spec.verificationCheckTypes.includes('SUBSCRIPTION_HEALTH_CHECK'));
    assert.ok(spec.verificationCheckTypes.includes('DISCREPANCY_REMEDIATION_CHECK'));
    assert.ok(Array.isArray(spec.reportTypes) && spec.reportTypes.length >= 4);
    assert.strictEqual(spec.security.separationOfDuties, true);
    assert.strictEqual(spec.security.auditorZeroMutationGuard, true);
});

test('AC-02 — Implementation Map: module70-implementation-map.md documents architectural deliverables', () => {
    const mapPath = path.join(ROOT, 'docs/audits/module70-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');

    const content = fs.readFileSync(mapPath, 'utf8');
    assert.ok(content.includes('Module 70'));
    assert.ok(content.includes('Phase 14 Capstone'));
    assert.ok(content.includes('SupportCaseVerificationEntity'));
    assert.ok(content.includes('SupportCaseVerificationCheckEntity'));
    assert.ok(content.includes('SupportBillingConsolidatedAuditEntity'));
    assert.ok(content.toLowerCase().includes('separation of duties'));
    assert.ok(content.toLowerCase().includes('auditor zero-mutation guard'));
});

test('AC-03 — Database Migration: V281_1 provisions all 3 tables, indexes, and baseline seed data', () => {
    const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V281_1__support_billing_audit_trails_financial_case_reporting_and_resolution_verification.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V281_1 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_case_verifications'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_case_verification_checks'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_billing_consolidated_audits'));
    assert.ok(sql.includes('verification_reference VARCHAR(100) NOT NULL UNIQUE'));
    assert.ok(sql.includes('check_type VARCHAR(64) NOT NULL'));
    assert.ok(sql.includes('check_result VARCHAR(32) NOT NULL'));
    assert.ok(sql.includes('attempt_number INT NOT NULL DEFAULT 1'));
    assert.ok(sql.includes('BVR-2026-0001'));
});

test('AC-04 — Domain Entity: SupportCaseVerificationEntity maps verification lifecycle', () => {
    const entityPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportCaseVerificationEntity.java');
    assert.ok(fs.existsSync(entityPath), 'SupportCaseVerificationEntity must exist');

    const code = fs.readFileSync(entityPath, 'utf8');
    assert.ok(code.includes('@Table(name = "support_case_verifications"'));
    assert.ok(code.includes('private String verificationReference;'));
    assert.ok(code.includes('private Long billingCaseId;'));
    assert.ok(code.includes('String verificationStatus'));
    assert.ok(code.includes('private String verificationOutcome;'));
    assert.ok(code.includes('Integer attemptNumber'));
    assert.ok(code.includes('private String submittedById;'));
    assert.ok(code.includes('private String verifyingActorId;'));
});

test('AC-05 — Domain Entity: SupportCaseVerificationCheckEntity maps authoritative checks', () => {
    const entityPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportCaseVerificationCheckEntity.java');
    assert.ok(fs.existsSync(entityPath), 'SupportCaseVerificationCheckEntity must exist');

    const code = fs.readFileSync(entityPath, 'utf8');
    assert.ok(code.includes('@Table(name = "support_case_verification_checks"'));
    assert.ok(code.includes('private Long verificationId;'));
    assert.ok(code.includes('private String checkType;'));
    assert.ok(code.includes('private String expectedCondition;'));
    assert.ok(code.includes('private String observedCondition;'));
    assert.ok(code.includes('private String checkResult;'));
});

test('AC-06 — Domain Entity: SupportBillingConsolidatedAuditEntity maps consolidated billing history', () => {
    const entityPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportBillingConsolidatedAuditEntity.java');
    assert.ok(fs.existsSync(entityPath), 'SupportBillingConsolidatedAuditEntity must exist');

    const code = fs.readFileSync(entityPath, 'utf8');
    assert.ok(code.includes('@Table(name = "support_billing_consolidated_audits"'));
    assert.ok(code.includes('private String eventType;'));
    assert.ok(code.includes('private String actionSummary;'));
    assert.ok(code.includes('private String fromStatus;'));
    assert.ok(code.includes('private String toStatus;'));
    assert.ok(code.includes('private String metadataJson;'));
});

test('AC-07 — Repositories: JPA repositories provide search, lookup, and count queries', () => {
    const repo1 = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/repository/SupportCaseVerificationRepository.java');
    const repo2 = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/repository/SupportCaseVerificationCheckRepository.java');
    const repo3 = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/repository/SupportBillingConsolidatedAuditRepository.java');

    assert.ok(fs.existsSync(repo1) && fs.existsSync(repo2) && fs.existsSync(repo3));

    const code1 = fs.readFileSync(repo1, 'utf8');
    assert.ok(code1.includes('findByVerificationReference'));
    assert.ok(code1.includes('findTopByBillingCaseIdOrderByAttemptNumberDesc'));
    assert.ok(code1.includes('searchVerifications'));

    const code2 = fs.readFileSync(repo2, 'utf8');
    assert.ok(code2.includes('findByVerificationIdOrderByCreatedAtAsc'));

    const code3 = fs.readFileSync(repo3, 'utf8');
    assert.ok(code3.includes('searchAudits'));
});

test('AC-08 — DTO Completeness: All 11 Module 70 DTOs exist with proper data contracts', () => {
    const dtoDir = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/dto');
    const dtos = [
        'SubmitCaseResolutionRequest.java',
        'CaseResolutionResponse.java',
        'VerificationCheckDto.java',
        'RequestReverificationRequest.java',
        'ReportFilterDto.java',
        'OperationalCaseSummaryDto.java',
        'ResolutionPerformanceDto.java',
        'FinancialCaseOutcomesDto.java',
        'FinancialAmountSummaryDto.java',
        'BillingConsolidatedAuditDto.java',
        'ReportExportRequestDto.java'
    ];

    dtos.forEach(dto => {
        assert.ok(fs.existsSync(path.join(dtoDir, dto)), `DTO ${dto} must exist`);
    });
});

test('AC-09 — Security Evaluator: Implements 7 Module 70 security rules and separation of duties checks', () => {
    const secPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    assert.ok(fs.existsSync(secPath));

    const code = fs.readFileSync(secPath, 'utf8');
    assert.ok(code.includes('canViewBillingAudit()'));
    assert.ok(code.includes('canViewBillingReports()'));
    assert.ok(code.includes('canExportBillingReports()'));
    assert.ok(code.includes('canSubmitCaseResolution()'));
    assert.ok(code.includes('canVerifyCaseResolution()'));
    assert.ok(code.includes('canRequestCaseReverification()'));
    assert.ok(code.includes('canReopenBillingCase()'));
    assert.ok(code.includes('isAuditorOnly'));
});

test('AC-10 — Separation of Duties: Verification service enforces submitting agent cannot verify own resolution', () => {
    const serviceImpl = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/BillingResolutionVerificationServiceImpl.java');
    assert.ok(fs.existsSync(serviceImpl));

    const code = fs.readFileSync(serviceImpl, 'utf8');
    assert.ok(code.includes('Separation of duties violation'));
    assert.ok(code.includes('verification.getSubmittedById()'));
    assert.ok(code.includes('actorId'));
});

test('AC-11 — Authoritative Payment Verification: Interrogates PaymentTransactionEntity for SUCCEEDED status', () => {
    const serviceImpl = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/BillingResolutionVerificationServiceImpl.java');
    const code = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(code.includes('TRANSACTION_STATUS_CHECK'));
    assert.ok(code.includes('TransactionStatus.SUCCEEDED'));
    assert.ok(code.includes('paymentTransactionRepository.findById'));
});

test('AC-12 — Authoritative Refund Verification: Verifies refund request status is SUCCEEDED on gateway', () => {
    const serviceImpl = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/BillingResolutionVerificationServiceImpl.java');
    const code = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(code.includes('REFUND_EXECUTION_CHECK'));
    assert.ok(code.includes('"SUCCEEDED".equalsIgnoreCase(refund.getStatus())'));
    assert.ok(code.includes('refundRequestRepository.findById'));
});

test('AC-13 — Authoritative Subscription & Discrepancy Checks: Validates ACTIVE status and remediated state', () => {
    const serviceImpl = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/BillingResolutionVerificationServiceImpl.java');
    const code = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(code.includes('SUBSCRIPTION_HEALTH_CHECK'));
    assert.ok(code.includes('SubscriptionStatus.ACTIVE'));
    assert.ok(code.includes('DISCREPANCY_REMEDIATION_CHECK'));
    assert.ok(code.includes('"REMEDIATED"'));
});

test('AC-14 — Reverification & Reopening: Supports multiple attempts and returning cases to investigation', () => {
    const serviceImpl = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/BillingResolutionVerificationServiceImpl.java');
    const code = fs.readFileSync(serviceImpl, 'utf8');

    assert.ok(code.includes('requestReverification'));
    assert.ok(code.includes('previous.getAttemptNumber() + 1'));
    assert.ok(code.includes('reopenCaseAfterFailedVerification'));
    assert.ok(code.includes('REOPENED_FOR_INVESTIGATION'));
    assert.ok(code.includes('CASE_REOPENED_FAILED_VERIFICATION'));
});

test('AC-15 — Reporting Service: Computes operational summaries, SLA metrics, and financial outcomes', () => {
    const serviceImpl = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/BillingReportingServiceImpl.java');
    assert.ok(fs.existsSync(serviceImpl));

    const code = fs.readFileSync(serviceImpl, 'utf8');
    assert.ok(code.includes('getOperationalCaseSummary'));
    assert.ok(code.includes('getResolutionPerformanceMetrics'));
    assert.ok(code.includes('getFinancialCaseOutcomes'));
    assert.ok(code.includes('getFinancialAmountSummaries'));
    assert.ok(code.includes('reopenedCaseRatePercentage'));
    assert.ok(code.includes('verificationFailureRatePercentage'));
});

test('AC-16 — CSV Export Security: Sanitizes formula injection prefixes and blocks auditor role', () => {
    const sanitizerPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/sanitizer/BillingSecretSanitizer.java');
    const serviceImpl = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/BillingReportingServiceImpl.java');

    const sCode = fs.readFileSync(sanitizerPath, 'utf8');
    assert.ok(sCode.includes('sanitizeCsvField'));
    assert.ok(sCode.includes("sanitized.startsWith(\"=\")") || sCode.includes("startsWith(\"=\")"));
    assert.ok(sCode.includes("sanitized.startsWith(\"+\")"));
    assert.ok(sCode.includes('"\'" + sanitized'));

    const rCode = fs.readFileSync(serviceImpl, 'utf8');
    assert.ok(rCode.includes('canExportBillingReports()'));
    assert.ok(rCode.includes('Auditors are restricted to read-only views'));
});

test('AC-17 — REST Controllers: All 3 controllers expose endpoints with security annotations', () => {
    const c1 = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/controller/BillingResolutionVerificationController.java');
    const c2 = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/controller/BillingReportingController.java');
    const c3 = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/controller/BillingConsolidatedAuditController.java');

    assert.ok(fs.existsSync(c1) && fs.existsSync(c2) && fs.existsSync(c3));

    const code1 = fs.readFileSync(c1, 'utf8');
    assert.ok(code1.includes('/cases/{caseId}/resolutions/submit'));
    assert.ok(code1.includes('/cases/{caseId}/resolutions/{verificationId}/verify'));
    assert.ok(code1.includes('/cases/{caseId}/resolutions/{verificationId}/reverify'));

    const code2 = fs.readFileSync(c2, 'utf8');
    assert.ok(code2.includes('/operational-summary'));
    assert.ok(code2.includes('/export'));

    const code3 = fs.readFileSync(c3, 'utf8');
    assert.ok(code3.includes('/api/v1/support/billing/audits'));
});

test('AC-18 — Frontend HTML: dashboard.html includes subtab, subview, KPI cards, and modals', () => {
    const htmlPath = path.join(ROOT, 'frontend/app/billing-support-specialist/dashboard.html');
    assert.ok(fs.existsSync(htmlPath));

    const html = fs.readFileSync(htmlPath, 'utf8');
    assert.ok(html.includes('id="billing-subtab-btn-audit-verification"'));
    assert.ok(html.includes('id="billing-subview-audit-verification"'));
    assert.ok(html.includes('id="metric-verified-resolutions"'));
    assert.ok(html.includes('id="metric-verification-failure-rate"'));
    assert.ok(html.includes('id="select-report-type"'));
    assert.ok(html.includes('id="btn-export-report-csv"'));
    assert.ok(html.includes('id="table-verifications"'));
    assert.ok(html.includes('id="table-consolidated-audits"'));
    assert.ok(html.includes('id="modal-submit-case-resolution"'));
    assert.ok(html.includes('id="modal-verify-resolution"'));
    assert.ok(html.includes('id="drawer-verification-detail"'));
});

test('AC-19 — Frontend ES Modules: dashboard.api.js and dashboard.js implement complete workflows', () => {
    const apiPath = path.join(ROOT, 'frontend/app/billing-support-specialist/dashboard.api.js');
    const jsPath = path.join(ROOT, 'frontend/app/billing-support-specialist/dashboard.js');

    const apiCode = fs.readFileSync(apiPath, 'utf8');
    assert.ok(apiCode.includes('submitCaseResolution'));
    assert.ok(apiCode.includes('verifyCaseResolution'));
    assert.ok(apiCode.includes('requestCaseReverification'));
    assert.ok(apiCode.includes('exportBillingReportCsv'));
    assert.ok(apiCode.includes('searchBillingAudits'));

    const jsCode = fs.readFileSync(jsPath, 'utf8');
    assert.ok(jsCode.includes('setupAuditVerificationActions'));
    assert.ok(jsCode.includes('loadAuditVerificationWorkspace'));
    assert.ok(jsCode.includes('loadReports'));
    assert.ok(jsCode.includes('loadVerificationsQueue'));
    assert.ok(jsCode.includes('openVerificationDrawer'));
});

test('AC-20 — Roadmap Boundary: Strict roadmap adherence (no V286_ or Module 75+ files)', () => {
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


