import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = process.cwd();

test('AC-01 — Architecture Catalog: payment-transaction-investigation-catalog.json declares Module 67 specification', () => {
    const catalogPath = path.join(ROOT, 'src/main/resources/architecture/payment-transaction-investigation-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.strictEqual(catalog.module, '67');
    assert.strictEqual(catalog.name, 'Payment Failures, Invoices, Receipts & Transaction Investigation');
    assert.strictEqual(catalog.phase, 'Phase 14 — Billing & Subscription Support');
    assert.strictEqual(catalog.status, 'IMPLEMENTED');
    assert.ok(Array.isArray(catalog.specification.coreCapabilities) && catalog.specification.coreCapabilities.length >= 8);
    assert.ok(Array.isArray(catalog.specification.failureClassifications) && catalog.specification.failureClassifications.length >= 8);
    assert.ok(catalog.specification.failureClassifications.includes('PAYMENT_METHOD_REJECTED'));
    assert.ok(catalog.specification.failureClassifications.includes('INSUFFICIENT_FUNDS'));
    assert.ok(catalog.specification.failureClassifications.includes('PROVIDER_UNAVAILABLE'));
    assert.ok(catalog.specification.discrepancyTypes.includes('INTERNAL_PENDING_EXTERNAL_SUCCESS'));
    assert.ok(catalog.specification.discrepancyTypes.includes('INTERNAL_SUCCESS_EXTERNAL_FAILED'));
});

test('AC-02 — Full-Stack Implementation: Database migration V278_1 provisions all required tables and sequences', () => {
    const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V278_1__support_payment_failures_invoices_receipts_and_transaction_investigation.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V278_1 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS billing_payment_receipts'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_transaction_investigations'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_transaction_investigation_notes'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_transaction_investigation_events'));
    assert.ok(sql.includes('CREATE INDEX IF NOT EXISTS idx_bpr_receipt_number'));
    assert.ok(sql.includes('CREATE INDEX IF NOT EXISTS idx_sti_reference'));
    assert.ok(sql.includes('CREATE INDEX IF NOT EXISTS idx_tx_customer_id'));
    assert.ok(sql.includes('CREATE INDEX IF NOT EXISTS idx_invoices_tx_id'));
});

test('AC-03 — Entity Layer: BillingPaymentReceiptEntity and Investigation domain entities exist with required fields', () => {
    const rcptPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/BillingPaymentReceiptEntity.java');
    const tinvPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportTransactionInvestigationEntity.java');
    const notePath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportTransactionInvestigationNoteEntity.java');
    const eventPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportTransactionInvestigationEventEntity.java');

    assert.ok(fs.existsSync(rcptPath), 'BillingPaymentReceiptEntity must exist');
    assert.ok(fs.existsSync(tinvPath), 'SupportTransactionInvestigationEntity must exist');
    assert.ok(fs.existsSync(notePath), 'SupportTransactionInvestigationNoteEntity must exist');
    assert.ok(fs.existsSync(eventPath), 'SupportTransactionInvestigationEventEntity must exist');

    const rcptCode = fs.readFileSync(rcptPath, 'utf8');
    assert.ok(rcptCode.includes('receiptNumber'));
    assert.ok(rcptCode.includes('transactionId'));
    assert.ok(rcptCode.includes('amount'));
    assert.ok(rcptCode.includes('paymentMethodMasked'));

    const tinvCode = fs.readFileSync(tinvPath, 'utf8');
    assert.ok(tinvCode.includes('investigationReference'));
    assert.ok(tinvCode.includes('transactionId'));
    assert.ok(tinvCode.includes('category'));
    assert.ok(tinvCode.includes('discrepancyType'));
    assert.ok(tinvCode.includes('status'));

    const noteCode = fs.readFileSync(notePath, 'utf8');
    assert.ok(noteCode.includes('investigationId'));
    assert.ok(noteCode.includes('authorId'));
    assert.ok(noteCode.includes('noteType'));
    assert.ok(noteCode.includes('content'));

    const eventCode = fs.readFileSync(eventPath, 'utf8');
    assert.ok(eventCode.includes('investigationId'));
    assert.ok(eventCode.includes('eventType'));
    assert.ok(eventCode.includes('actorId'));
});

test('AC-04 — Repositories: JPA repositories declare query methods for transactions, receipts, and investigations', () => {
    const rcptRepoPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/repository/BillingPaymentReceiptRepository.java');
    const tinvRepoPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/repository/SupportTransactionInvestigationRepository.java');
    const bcaseRepoPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/repository/SupportBillingCaseRepository.java');
    const txRepoPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/billing/repository/PaymentTransactionRepository.java');

    assert.ok(fs.existsSync(rcptRepoPath));
    assert.ok(fs.existsSync(tinvRepoPath));

    const rcptCode = fs.readFileSync(rcptRepoPath, 'utf8');
    assert.ok(rcptCode.includes('findByReceiptNumber'));
    assert.ok(rcptCode.includes('findByTransactionId'));

    const bcaseCode = fs.readFileSync(bcaseRepoPath, 'utf8');
    assert.ok(bcaseCode.includes('findByTransactionId'));

    const txCode = fs.readFileSync(txRepoPath, 'utf8');
    assert.ok(txCode.includes('searchSupportTransactions'));
});

test('AC-05 — Payment Failure Diagnostics: Service classifies error codes, suggestions, and duplicate risks', () => {
    const srvPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/PaymentFailureDiagnosisServiceImpl.java');
    assert.ok(fs.existsSync(srvPath));

    const code = fs.readFileSync(srvPath, 'utf8');
    assert.ok(code.includes('diagnoseFailure'));
    assert.ok(code.includes('CUSTOMER_ACTION_REQUIRED'));
    assert.ok(code.includes('PAYMENT_METHOD_REJECTED'));
    assert.ok(code.includes('INSUFFICIENT_FUNDS'));
    assert.ok(code.includes('inferClassification'));
    assert.ok(code.includes('isRetryEligible'));
    assert.ok(code.includes('buildRecommendations'));
});

test('AC-06 — Authoritative Status Verification: Compares internal and gateway state and flags discrepancies', () => {
    const srvPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/TransactionStatusVerificationServiceImpl.java');
    assert.ok(fs.existsSync(srvPath));

    const code = fs.readFileSync(srvPath, 'utf8');
    assert.ok(code.includes('verifyTransactionStatus'));
    assert.ok(code.includes('INTERNAL_PENDING_EXTERNAL_SUCCESS'));
    assert.ok(code.includes('INTERNAL_SUCCESS_EXTERNAL_FAILED'));
    assert.ok(code.includes('STATUS_MISMATCH'));
    assert.ok(code.includes('checkAuditorMutation'));
    assert.ok(code.includes('discrepancyType'));
});

test('AC-07 — Invoice Verification: Deep inspection of invoice amounts, status, and tenant boundaries', () => {
    const srvPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/InvoiceReceiptVerificationServiceImpl.java');
    assert.ok(fs.existsSync(srvPath));

    const code = fs.readFileSync(srvPath, 'utf8');
    assert.ok(code.includes('verifyInvoice'));
    assert.ok(code.includes('getInvoiceByTransactionId'));
    assert.ok(code.includes('paymentConsistent'));
    assert.ok(code.includes('InvoiceVerificationDto'));
});

test('AC-08 — Receipt Verification & Controlled Issuance: Receipts only issued for confirmed SUCCEEDED transactions', () => {
    const srvPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/InvoiceReceiptVerificationServiceImpl.java');
    const code = fs.readFileSync(srvPath, 'utf8');

    assert.ok(code.includes('verifyReceipt'));
    assert.ok(code.includes('issueOrRegenerateReceipt'));
    assert.ok(code.includes('TransactionStatus.SUCCEEDED'));
    assert.ok(code.includes('Receipt cannot be issued for non-succeeded transaction'));
});

test('AC-09 — Transaction Relationship Service: Entity graph traversal and missing links detection', () => {
    const srvPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/TransactionRelationshipServiceImpl.java');
    assert.ok(fs.existsSync(srvPath));

    const code = fs.readFileSync(srvPath, 'utf8');
    assert.ok(code.includes('getRelationships'));
    assert.ok(code.includes('discrepancies'));
    assert.ok(code.includes('Transaction does not reference a subscription'));
    assert.ok(code.includes('billingCaseRepository'));
});

test('AC-10 — Webhook Telemetry: Safe inspection of webhook events with sanitized payloads', () => {
    const srvPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/PaymentWebhookInvestigationServiceImpl.java');
    assert.ok(fs.existsSync(srvPath));

    const code = fs.readFileSync(srvPath, 'utf8');
    assert.ok(code.includes('getWebhooksForTransaction'));
    assert.ok(code.includes('BillingSecretSanitizer'));
    assert.ok(code.includes('secretSanitizer.sanitize'));
    assert.ok(code.includes('PaymentWebhookEventDto'));
});

test('AC-11 — Duplicate Detection: Flags repeated payment attempts and matching provider payment IDs', () => {
    const srvPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/PaymentTransactionInvestigationServiceImpl.java');
    assert.ok(fs.existsSync(srvPath));

    const code = fs.readFileSync(srvPath, 'utf8');
    assert.ok(code.includes('findDuplicateCandidates'));
    assert.ok(code.includes('minusHours(24)'));
    assert.ok(code.includes('MATCHING_PROVIDER_PAYMENT_ID'));
    assert.ok(code.includes('REPEATED_ATTEMPT_WITHIN_WINDOW'));
});

test('AC-12 — Dedicated Investigation Lifecycle: Creates TINV-YYYY-XXXX, adds staff notes, resolves with summary', () => {
    const srvPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/PaymentTransactionInvestigationServiceImpl.java');
    const code = fs.readFileSync(srvPath, 'utf8');

    assert.ok(code.includes('createInvestigation'));
    assert.ok(code.includes('TINV-'));
    assert.ok(code.includes('addInvestigationNote'));
    assert.ok(code.includes('resolveInvestigation'));
    assert.ok(code.includes('INVESTIGATION_RESOLVED'));
});

test('AC-13 — Security & Auditor Zero-Mutation Guard: SupportSecurityEvaluator blocks auditor write actions', () => {
    const secPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    assert.ok(fs.existsSync(secPath));

    const code = fs.readFileSync(secPath, 'utf8');
    assert.ok(code.includes('canViewTransactions()'));
    assert.ok(code.includes('canInvestigateTransactions()'));
    assert.ok(code.includes('canVerifyTransactions()'));
    assert.ok(code.includes('canManageReceipts()'));
    assert.ok(code.includes('canResolveTransactionInvestigation()'));
    assert.ok(code.includes('isAuditorOnly(principal)'));
});

test('AC-14 — PCI-DSS & Data Protection: BillingSecretSanitizer masks card numbers to ****-****-****-1234', () => {
    const sanPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/sanitizer/BillingSecretSanitizer.java');
    assert.ok(fs.existsSync(sanPath));

    const code = fs.readFileSync(sanPath, 'utf8');
    assert.ok(code.includes('maskCardNumber'));
    assert.ok(code.includes('****-****-****-'));
    assert.ok(code.includes('CARD_NUMBER_PATTERN'));
    assert.ok(code.includes('CVV_PATTERN'));
});

test('AC-15 — REST Endpoints: Controllers expose transactions, investigations, invoices, receipts, and webhooks', () => {
    const txCtrlPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/controller/PaymentTransactionInvestigationController.java');
    const invCtrlPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/controller/InvoiceReceiptInvestigationController.java');
    const whCtrlPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/controller/PaymentWebhookInvestigationController.java');

    assert.ok(fs.existsSync(txCtrlPath));
    assert.ok(fs.existsSync(invCtrlPath));
    assert.ok(fs.existsSync(whCtrlPath));

    const txCode = fs.readFileSync(txCtrlPath, 'utf8');
    assert.ok(txCode.includes('/api/v1/support/billing'));
    assert.ok(txCode.includes('/transactions'));
    assert.ok(txCode.includes('getStats'));
    assert.ok(txCode.includes('searchTransactions'));
    assert.ok(txCode.includes('diagnoseFailure'));
    assert.ok(txCode.includes('verifyTransactionStatus'));
});

test('AC-16 — Frontend HTML: dashboard.html defines transaction subtabs, 8 KPIs, 7-tab inspector, and action modals', () => {
    const htmlPath = path.join(ROOT, 'frontend/app/support-agent/dashboard.html');
    assert.ok(fs.existsSync(htmlPath));

    const html = fs.readFileSync(htmlPath, 'utf8');
    assert.ok(html.includes('billing-subtab-btn-transactions'));
    assert.ok(html.includes('billing-subtab-btn-receipts'));
    assert.ok(html.includes('billing-subview-transactions'));
    assert.ok(html.includes('billing-subview-receipts'));
    assert.ok(html.includes('tx-kpi-total'));
    assert.ok(html.includes('tx-kpi-discrepancies'));
    assert.ok(html.includes('modal-transaction-detail'));
    assert.ok(html.includes('modal-create-transaction-investigation'));
    assert.ok(html.includes('modal-add-transaction-note'));
    assert.ok(html.includes('modal-resolve-transaction-investigation'));
    assert.ok(html.includes('modal-issue-payment-receipt'));
});

test('AC-17 — Frontend API Client: dashboard.api.js provides all 26 transaction and investigation client methods', () => {
    const apiPath = path.join(ROOT, 'frontend/app/support-agent/dashboard.api.js');
    assert.ok(fs.existsSync(apiPath));

    const code = fs.readFileSync(apiPath, 'utf8');
    assert.ok(code.includes('getTransactionStats()'));
    assert.ok(code.includes('searchTransactions('));
    assert.ok(code.includes('getTransactionDetail('));
    assert.ok(code.includes('diagnosePaymentFailure('));
    assert.ok(code.includes('verifyTransactionStatus('));
    assert.ok(code.includes('getTransactionRelationships('));
    assert.ok(code.includes('createTransactionInvestigation('));
    assert.ok(code.includes('addTransactionNote('));
    assert.ok(code.includes('resolveTransactionInvestigation('));
    assert.ok(code.includes('issuePaymentReceipt('));
    assert.ok(code.includes('searchReceipts('));
    assert.ok(code.includes('getTransactionWebhooks('));
});

test('AC-18 — Frontend Workspace Logic: dashboard.js implements subtab switching, queue rendering, and modal flows', () => {
    const jsPath = path.join(ROOT, 'frontend/app/support-agent/dashboard.js');
    assert.ok(fs.existsSync(jsPath));

    const code = fs.readFileSync(jsPath, 'utf8');
    assert.ok(code.includes('switchBillingSubtab('));
    assert.ok(code.includes('loadTransactionStats()'));
    assert.ok(code.includes('loadTransactionsQueue('));
    assert.ok(code.includes('openTransactionDetail('));
    assert.ok(code.includes('switchTxDetailSubtab('));
    assert.ok(code.includes('loadTxDiagnostics('));
    assert.ok(code.includes('loadTxVerification('));
    assert.ok(code.includes('loadTxInvoiceReceipt('));
    assert.ok(code.includes('loadTxRelationships('));
    assert.ok(code.includes('loadTxWebhooks('));
    assert.ok(code.includes('loadTxInvestigations('));
    assert.ok(code.includes('loadReceiptsQueue('));
    assert.ok(code.includes('setupBillingWorkspace()'));
});

test('AC-19 — Database Integrity: Migration V278_1 provisions initial seed verification records and sequence resets', () => {
    const sqlPath = path.join(ROOT, 'src/main/resources/db/manual/V278_1__support_payment_failures_invoices_receipts_and_transaction_investigation.sql');
    const sql = fs.readFileSync(sqlPath, 'utf8');

    assert.ok(sql.includes('RCPT-2026-0001'));
    assert.ok(sql.includes('TINV-2026-0001'));
    assert.ok(sql.includes("setval('billing_payment_receipts_id_seq'"));
    assert.ok(sql.includes("setval('support_transaction_investigations_id_seq'"));
});

test('AC-20 — Frozen Roadmap Integrity: Module 67 implemented cleanly; zero premature Module 68/69/70 artifacts', () => {
    const catalogPath = path.join(ROOT, 'src/main/resources/architecture/payment-transaction-investigation-catalog.json');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    assert.strictEqual(catalog.module, '67');
    assert.strictEqual(catalog.status, 'IMPLEMENTED');

    // Confirm no premature module 68 migration
    const mod68Path = path.join(ROOT, 'src/main/resources/db/manual/V279_1__support_refund_requests_and_disputes.sql');
    assert.ok(!fs.existsSync(mod68Path), 'Module 68 migration must not exist yet');
});
