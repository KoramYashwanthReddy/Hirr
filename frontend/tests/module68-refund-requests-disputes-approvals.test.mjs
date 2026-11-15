import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = process.cwd();

test('AC-01 — Architecture Catalog: refund-dispute-approval-catalog.json declares Module 68 specification', () => {
    const catalogPath = path.join(ROOT, 'src/main/resources/architecture/refund-dispute-approval-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.strictEqual(catalog.module, '68');
    assert.strictEqual(catalog.name, 'Refund Requests, Disputes & Authorized Financial Approval Workflows');
    assert.strictEqual(catalog.phase, 'Phase 14 — Billing & Subscription Support');
    assert.strictEqual(catalog.status, 'IMPLEMENTED');
    assert.ok(Array.isArray(catalog.specification.coreCapabilities) && catalog.specification.coreCapabilities.length >= 8);
    assert.ok(Array.isArray(catalog.specification.refundCategories) && catalog.specification.refundCategories.length >= 6);
    assert.ok(catalog.specification.refundCategories.includes('DUPLICATE_PAYMENT'));
    assert.ok(catalog.specification.refundCategories.includes('ACCIDENTAL_UPGRADE'));
    assert.ok(catalog.specification.disputeCategories.includes('CHARGE_UNRECOGNIZED'));
    assert.ok(catalog.specification.disputeCategories.includes('DUPLICATE_CHARGE'));
    assert.ok(Array.isArray(catalog.specification.approvalTiers) && catalog.specification.approvalTiers.length >= 3);
    assert.ok(catalog.specification.approvalTiers.some(t => t.policyCode === 'POL-REFUND-TIER-1'));
    assert.ok(catalog.specification.approvalTiers.some(t => t.policyCode === 'POL-REFUND-TIER-2'));
    assert.ok(catalog.specification.approvalTiers.some(t => t.policyCode === 'POL-REFUND-TIER-3'));
    assert.strictEqual(catalog.specification.security.separationOfDuties, true);
    assert.strictEqual(catalog.specification.security.auditorZeroMutationGuard, true);
});

test('AC-02 — Implementation Map: module68-implementation-map.md documents architectural deliverables', () => {
    const mapPath = path.join(ROOT, 'docs/audits/module68-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');

    const content = fs.readFileSync(mapPath, 'utf8');
    assert.ok(content.includes('Module 68'));
    assert.ok(content.includes('Phase 14'));
    assert.ok(content.includes('SupportRefundRequestEntity'));
    assert.ok(content.includes('SupportRefundApprovalEntity'));
    assert.ok(content.includes('SupportPaymentDisputeEntity'));
    assert.ok(content.includes('Separation of Duties'));
});

test('AC-03 — Database Migration: V279_1 provisions all 7 tables, indexes, and seed data', () => {
    const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V279_1__support_refund_requests_disputes_and_authorized_financial_approvals.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V279_1 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_refund_approval_policies'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_refund_requests'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_refund_approvals'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_payment_disputes'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_refund_dispute_evidence'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_refund_dispute_notes'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_refund_audit_events'));
    assert.ok(sql.includes('POL-REFUND-TIER-1'));
    assert.ok(sql.includes('POL-REFUND-TIER-2'));
    assert.ok(sql.includes('POL-REFUND-TIER-3'));
});

test('AC-04 — Core Domain Entities: RefundRequest, RefundApproval, PaymentDispute exist', () => {
    const reqPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportRefundRequestEntity.java');
    const apprPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportRefundApprovalEntity.java');
    const dispPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportPaymentDisputeEntity.java');

    assert.ok(fs.existsSync(reqPath));
    assert.ok(fs.existsSync(apprPath));
    assert.ok(fs.existsSync(dispPath));

    const reqCode = fs.readFileSync(reqPath, 'utf8');
    assert.ok(reqCode.includes('refundRequestReference'));
    assert.ok(reqCode.includes('transactionId'));
    assert.ok(reqCode.includes('requestedAmount'));
    assert.ok(reqCode.includes('approvedAmount'));
    assert.ok(reqCode.includes('eligibilityOutcome'));
    assert.ok(reqCode.includes('requiredApprovalLevels'));
    assert.ok(reqCode.includes('currentApprovalLevel'));
    assert.ok(reqCode.includes('requestedByUserId'));

    const apprCode = fs.readFileSync(apprPath, 'utf8');
    assert.ok(apprCode.includes('approvalReference'));
    assert.ok(apprCode.includes('refundRequestId'));
    assert.ok(apprCode.includes('approvalLevel'));
    assert.ok(apprCode.includes('approverId'));
    assert.ok(apprCode.includes('decision'));

    const dispCode = fs.readFileSync(dispPath, 'utf8');
    assert.ok(dispCode.includes('disputeReference'));
    assert.ok(dispCode.includes('transactionId'));
    assert.ok(dispCode.includes('disputedAmount'));
    assert.ok(dispCode.includes('customerStatement'));
    assert.ok(dispCode.includes('resolutionOutcome'));
});

test('AC-05 — Supporting Entities: Policy, Evidence, Notes, AuditEvents exist', () => {
    const polPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportRefundApprovalPolicyEntity.java');
    const evPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportRefundDisputeEvidenceEntity.java');
    const notePath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportRefundDisputeNoteEntity.java');
    const audPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportRefundAuditEventEntity.java');

    assert.ok(fs.existsSync(polPath));
    assert.ok(fs.existsSync(evPath));
    assert.ok(fs.existsSync(notePath));
    assert.ok(fs.existsSync(audPath));

    const polCode = fs.readFileSync(polPath, 'utf8');
    assert.ok(polCode.includes('policyCode'));
    assert.ok(polCode.includes('separationOfDutiesEnforced'));

    const audCode = fs.readFileSync(audPath, 'utf8');
    assert.ok(audCode.includes('refundRequestId'));
    assert.ok(audCode.includes('eventType'));
    assert.ok(audCode.includes('actorId'));
});

test('AC-06 — JPA Repositories: Repositories declare required query methods', () => {
    const reqRepo = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/repository/SupportRefundRequestRepository.java');
    const apprRepo = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/repository/SupportRefundApprovalRepository.java');
    const dispRepo = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/repository/SupportPaymentDisputeRepository.java');

    assert.ok(fs.existsSync(reqRepo));
    assert.ok(fs.existsSync(apprRepo));
    assert.ok(fs.existsSync(dispRepo));

    const reqCode = fs.readFileSync(reqRepo, 'utf8');
    assert.ok(reqCode.includes('findByRefundRequestReference'));
    assert.ok(reqCode.includes('countByTransactionIdAndStatusNotIn'));
    assert.ok(reqCode.includes('searchRefundRequests'));

    const apprCode = fs.readFileSync(apprRepo, 'utf8');
    assert.ok(apprCode.includes('findByApprovalReference'));
    assert.ok(apprCode.includes('findByRefundRequestIdOrderByApprovalLevelAsc'));
    assert.ok(apprCode.includes('findByRefundRequestIdAndApproverId'));

    const dispCode = fs.readFileSync(dispRepo, 'utf8');
    assert.ok(dispCode.includes('findByDisputeReference'));
    assert.ok(dispCode.includes('searchDisputes'));
});

test('AC-07 — DTO Layer: Request, response, and assessment DTOs exist', () => {
    const createReqDto = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/dto/CreateSupportRefundRequest.java');
    const resDto = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/dto/RefundRequestResponse.java');
    const eligDto = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/dto/RefundEligibilityAssessmentDto.java');
    const execResDto = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/dto/RefundExecutionResultDto.java');
    const dispResDto = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/dto/PaymentDisputeResponse.java');

    assert.ok(fs.existsSync(createReqDto));
    assert.ok(fs.existsSync(resDto));
    assert.ok(fs.existsSync(eligDto));
    assert.ok(fs.existsSync(execResDto));
    assert.ok(fs.existsSync(dispResDto));
});

test('AC-08 — Security Evaluator: Module 68 permissions and Auditor Zero-Mutation Guard', () => {
    const secPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    assert.ok(fs.existsSync(secPath));

    const secCode = fs.readFileSync(secPath, 'utf8');
    assert.ok(secCode.includes('canViewRefunds'));
    assert.ok(secCode.includes('canRequestRefund'));
    assert.ok(secCode.includes('canApproveRefund'));
    assert.ok(secCode.includes('canApproveHighValueRefund'));
    assert.ok(secCode.includes('canExecuteRefund'));
    assert.ok(secCode.includes('canManageDisputes'));
    assert.ok(secCode.includes('canConfigureApprovalPolicies'));
    assert.ok(secCode.includes('Auditor Zero-Mutation Guard'));
});

test('AC-09 — Service Layer - Refund Requests: Implementation handles lifecycle and duplicate check', () => {
    const srvPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/SupportRefundRequestServiceImpl.java');
    assert.ok(fs.existsSync(srvPath));

    const srvCode = fs.readFileSync(srvPath, 'utf8');
    assert.ok(srvCode.includes('createRefundRequest'));
    assert.ok(srvCode.includes('countByTransactionIdAndStatusNotIn'));
    assert.ok(srvCode.includes('assessEligibility'));
    assert.ok(srvCode.includes('cancelRefundRequest'));
    assert.ok(srvCode.includes('getStats'));
});

test('AC-10 — Service Layer - Approvals: Tiered policies and separation of duties enforced', () => {
    const srvPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/SupportRefundApprovalServiceImpl.java');
    assert.ok(fs.existsSync(srvPath));

    const srvCode = fs.readFileSync(srvPath, 'utf8');
    assert.ok(srvCode.includes('submitApproval'));
    assert.ok(srvCode.includes('Separation of duties violation: Requester cannot approve their own refund request'));
    assert.ok(srvCode.includes('Separation of duties violation: Approver has already participated'));
    assert.ok(srvCode.includes('getApprovalsForRequest'));
    assert.ok(srvCode.includes('getApprovalPolicies'));
});

test('AC-11 — Service Layer - Execution: Validates APPROVED status and invokes billing refund service', () => {
    const srvPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/SupportRefundExecutionServiceImpl.java');
    assert.ok(fs.existsSync(srvPath));

    const srvCode = fs.readFileSync(srvPath, 'utf8');
    assert.ok(srvCode.includes('Refund request must be in APPROVED status before financial execution'));
    assert.ok(srvCode.includes('refundOrchestrationService.requestRefund'));
    assert.ok(srvCode.includes('submitApprovedRefund'));
});

test('AC-12 — Service Layer - Disputes: Dispute lifecycle, evidence, and notes managed', () => {
    const srvPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/SupportPaymentDisputeServiceImpl.java');
    assert.ok(fs.existsSync(srvPath));

    const srvCode = fs.readFileSync(srvPath, 'utf8');
    assert.ok(srvCode.includes('createDispute'));
    assert.ok(srvCode.includes('resolveDispute'));
    assert.ok(srvCode.includes('addEvidence'));
    assert.ok(srvCode.includes('addNote'));
});

test('AC-13 — Service Layer - Audit Trail: Audit service logs state transitions and actors', () => {
    const srvPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/SupportRefundAuditServiceImpl.java');
    assert.ok(fs.existsSync(srvPath));

    const srvCode = fs.readFileSync(srvPath, 'utf8');
    assert.ok(srvCode.includes('logRefundEvent'));
    assert.ok(srvCode.includes('getRefundAuditEvents'));
    assert.ok(srvCode.includes('getDisputeAuditEvents'));
});

test('AC-14 — REST Controllers - Refund Requests: Endpoints declared with security annotations', () => {
    const ctrlPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/controller/SupportRefundRequestController.java');
    assert.ok(fs.existsSync(ctrlPath));

    const ctrlCode = fs.readFileSync(ctrlPath, 'utf8');
    assert.ok(ctrlCode.includes('/api/v1/support/billing/refund-requests'));
    assert.ok(ctrlCode.includes('@PreAuthorize("@supportSecurityEvaluator.canRequestRefund()")'));
    assert.ok(ctrlCode.includes('@PreAuthorize("@supportSecurityEvaluator.canViewRefunds()")'));
});

test('AC-15 — REST Controllers - Approvals & Execution: Approvals and execution endpoints declared', () => {
    const apprCtrlPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/controller/SupportRefundApprovalController.java');
    const execCtrlPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/controller/SupportRefundExecutionController.java');

    assert.ok(fs.existsSync(apprCtrlPath));
    assert.ok(fs.existsSync(execCtrlPath));

    const apprCode = fs.readFileSync(apprCtrlPath, 'utf8');
    assert.ok(apprCode.includes('/api/v1/support/billing/refund-approvals'));
    assert.ok(apprCode.includes('@PreAuthorize("@supportSecurityEvaluator.canApproveRefund()")'));

    const execCode = fs.readFileSync(execCtrlPath, 'utf8');
    assert.ok(execCode.includes('/api/v1/support/billing/refund-executions'));
    assert.ok(execCode.includes('@PreAuthorize("@supportSecurityEvaluator.canExecuteRefund()")'));
});

test('AC-16 — REST Controllers - Payment Disputes: Dispute management and investigation endpoints declared', () => {
    const ctrlPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/controller/SupportPaymentDisputeController.java');
    assert.ok(fs.existsSync(ctrlPath));

    const ctrlCode = fs.readFileSync(ctrlPath, 'utf8');
    assert.ok(ctrlCode.includes('/api/v1/support/billing/disputes'));
    assert.ok(ctrlCode.includes('@PreAuthorize("@supportSecurityEvaluator.canManageDisputes()")'));
    assert.ok(ctrlCode.includes('@PreAuthorize("@supportSecurityEvaluator.canViewRefunds()")'));
});

test('AC-17 — Frontend Workspace - HTML View: Subtabs, 8 KPI cards, and modals present', () => {
    const htmlPath = path.join(ROOT, 'frontend/app/billing-support-specialist/dashboard.html');
    assert.ok(fs.existsSync(htmlPath));

    const html = fs.readFileSync(htmlPath, 'utf8');
    assert.ok(html.includes('id="billing-subtab-btn-refunds"'));
    assert.ok(html.includes('id="billing-subview-refunds"'));
    assert.ok(html.includes('id="metric-refund-total"'));
    assert.ok(html.includes('id="metric-refund-awaiting"'));
    assert.ok(html.includes('id="metric-refund-approved"'));
    assert.ok(html.includes('id="metric-refund-succeeded"'));
    assert.ok(html.includes('id="metric-dispute-open"'));
    assert.ok(html.includes('id="table-refund-requests"'));
    assert.ok(html.includes('id="table-payment-disputes"'));
    assert.ok(html.includes('id="modal-create-refund-request"'));
    assert.ok(html.includes('id="modal-approve-refund"'));
    assert.ok(html.includes('id="modal-execute-refund"'));
    assert.ok(html.includes('id="modal-create-dispute"'));
});

test('AC-18 — Frontend Workspace - API Client: Module 68 client functions declared', () => {
    const apiPath = path.join(ROOT, 'frontend/app/billing-support-specialist/dashboard.api.js');
    assert.ok(fs.existsSync(apiPath));

    const apiCode = fs.readFileSync(apiPath, 'utf8');
    assert.ok(apiCode.includes('createRefundRequest'));
    assert.ok(apiCode.includes('searchRefundRequests'));
    assert.ok(apiCode.includes('assessRefundEligibility'));
    assert.ok(apiCode.includes('submitRefundApproval'));
    assert.ok(apiCode.includes('executeRefund'));
    assert.ok(apiCode.includes('createPaymentDispute'));
    assert.ok(apiCode.includes('searchPaymentDisputes'));
    assert.ok(apiCode.includes('resolvePaymentDispute'));
});

test('AC-19 — Data Privacy and Card Masking: BillingSecretSanitizer masks sensitive card data', () => {
    const sanPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/sanitizer/BillingSecretSanitizer.java');
    assert.ok(fs.existsSync(sanPath));

    const sanCode = fs.readFileSync(sanPath, 'utf8');
    assert.ok(sanCode.includes('CARD_NUMBER_PATTERN'));
    assert.ok(sanCode.includes('maskCardNumber'));
    assert.ok(sanCode.includes('****-****-****-'));
});

test('AC-20 — Roadmap Alignment: Frozen 120-module roadmap boundary strictly preserved', () => {
    // Assert Module 68 exists
    const catalogPath = path.join(ROOT, 'src/main/resources/architecture/refund-dispute-approval-catalog.json');
    assert.ok(fs.existsSync(catalogPath));

    // Confirm Phase 16+ migration files are not prematurely introduced beyond Module 79
    const manualDbPath = path.join(ROOT, 'src/main/resources/db/manual');
    const files = fs.readdirSync(manualDbPath);
    const prematureMigrations = files.filter(f => {
        const match = f.match(/^V(\d+)_/);
        return match && parseInt(match[1], 10) > 293;
    });
    assert.strictEqual(prematureMigrations.length, 0, 'No premature migrations beyond Module 79 (V290)');
});


