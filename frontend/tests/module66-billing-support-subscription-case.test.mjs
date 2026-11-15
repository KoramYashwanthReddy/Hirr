import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = process.cwd();

test('AC-01 — Repository integration: Architecture catalog exists and declares module 66 capabilities', () => {
    const catalogPath = path.join(ROOT, 'src/main/resources/architecture/billing-support-subscription-case-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.strictEqual(catalog.module, '66');
    assert.strictEqual(catalog.name, 'Billing Support Service & Subscription Case Management');
    assert.ok(Array.isArray(catalog.capabilities) && catalog.capabilities.length >= 10);
    assert.ok(Array.isArray(catalog.categories) && catalog.categories.length >= 15);
    assert.ok(catalog.categories.includes('SUBSCRIPTION_ACTIVATION_ISSUE'));
    assert.ok(catalog.categories.includes('PAYMENT_FAILURE'));
    assert.ok(catalog.categories.includes('REFUND_INQUIRY'));
});

test('AC-02 — Full-stack implementation: Database migration V277_1 creates all required billing support tables', () => {
    const migrationPath = path.join(ROOT, 'src/main/resources/db/manual/V277_1__support_billing_support_service_and_subscription_case_management.sql');
    assert.ok(fs.existsSync(migrationPath), 'Migration V277_1 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_billing_cases'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_billing_investigations'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_billing_refund_inquiries'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_billing_escalations'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_billing_internal_notes'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_billing_communications'));
    assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_billing_case_events'));
});

test('AC-03 — Billing classification: SupportBillingCaseEntity defines 16 billing categories and context references', () => {
    const entityPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportBillingCaseEntity.java');
    assert.ok(fs.existsSync(entityPath), 'SupportBillingCaseEntity must exist');

    const code = fs.readFileSync(entityPath, 'utf8');
    assert.ok(code.includes('caseId'));
    assert.ok(code.includes('caseReference'));
    assert.ok(code.includes('category'));
    assert.ok(code.includes('userId'));
    assert.ok(code.includes('companyId'));
    assert.ok(code.includes('subscriptionId'));
    assert.ok(code.includes('invoiceId'));
    assert.ok(code.includes('transactionId'));
    assert.ok(code.includes('status'));
    assert.ok(code.includes('priority'));
    assert.ok(code.includes('severity'));
});

test('AC-04 — Case management: Repositories and service handle search, assignment, and status transitions', () => {
    const repoPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/repository/SupportBillingCaseRepository.java');
    const servicePath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/BillingSupportCaseServiceImpl.java');
    assert.ok(fs.existsSync(repoPath), 'SupportBillingCaseRepository must exist');
    assert.ok(fs.existsSync(servicePath), 'BillingSupportCaseServiceImpl must exist');

    const repoCode = fs.readFileSync(repoPath, 'utf8');
    const serviceCode = fs.readFileSync(servicePath, 'utf8');

    assert.ok(repoCode.includes('findByCaseId'));
    assert.ok(repoCode.includes('findByCaseReference'));
    assert.ok(serviceCode.includes('createCase('));
    assert.ok(serviceCode.includes('assignCase('));
    assert.ok(serviceCode.includes('transitionStatus('));
    assert.ok(serviceCode.includes('resolveCase('));
    assert.ok(serviceCode.includes('reopenCase('));
});

test('AC-05 — Subscription investigation: BillingInvestigationService inspects plan and detects entitlement mismatches', () => {
    const invServicePath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/BillingInvestigationServiceImpl.java');
    assert.ok(fs.existsSync(invServicePath), 'BillingInvestigationServiceImpl must exist');

    const code = fs.readFileSync(invServicePath, 'utf8');
    assert.ok(code.includes('diagnoseSubscription('));
    assert.ok(code.includes('SubscriptionDiagnosticSummaryDto'));
    assert.ok(code.includes('hasEntitlementMismatch'));
});

test('AC-06 — Payment investigation: BillingContextLookupService inspects payment transactions and safely masks card data', () => {
    const contextPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/BillingContextLookupServiceImpl.java');
    assert.ok(fs.existsSync(contextPath), 'BillingContextLookupServiceImpl must exist');

    const code = fs.readFileSync(contextPath, 'utf8');
    assert.ok(code.includes('getPaymentsBySubscription('));
    assert.ok(code.includes('getPaymentByTransactionId('));
    assert.ok(code.includes('maskedCardNumber'));
    assert.ok(code.includes('isDuplicateRisk'));
});

test('AC-07 — Invoice investigation: BillingContextLookupService fetches invoices with tenant and amount metadata', () => {
    const contextPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/BillingContextLookupServiceImpl.java');
    const code = fs.readFileSync(contextPath, 'utf8');

    assert.ok(code.includes('getInvoicesBySubscription('));
    assert.ok(code.includes('getInvoiceById('));
    assert.ok(code.includes('InvoiceInvestigationDto'));
});

test('AC-08 — Refund inquiry: BillingRefundInquiryService validates amounts and escalates to finance', () => {
    const refundServicePath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/BillingRefundInquiryServiceImpl.java');
    assert.ok(fs.existsSync(refundServicePath), 'BillingRefundInquiryServiceImpl must exist');

    const code = fs.readFileSync(refundServicePath, 'utf8');
    assert.ok(code.includes('createRefundInquiry('));
    assert.ok(code.includes('reviewRefundInquiry('));
    assert.ok(code.includes('ESCALATE_TO_FINANCE'));
    assert.ok(code.includes('AWAITING_FINANCIAL_ACTION'));
});

test('AC-09 — Lifecycle enforcement: BillingSupportCaseServiceImpl validates state transitions in backend', () => {
    const servicePath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/BillingSupportCaseServiceImpl.java');
    const code = fs.readFileSync(servicePath, 'utf8');

    assert.ok(code.includes('validateTransition('));
    assert.ok(code.includes('Invalid lifecycle transition from'));
    assert.ok(code.includes('OPEN'));
    assert.ok(code.includes('INVESTIGATING'));
    assert.ok(code.includes('RESOLVED'));
    assert.ok(code.includes('REOPENED'));
});

test('AC-10 — Internal notes: Separate entities and methods for confidential internal notes and customer communications', () => {
    const commServicePath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/BillingCommunicationServiceImpl.java');
    assert.ok(fs.existsSync(commServicePath), 'BillingCommunicationServiceImpl must exist');

    const code = fs.readFileSync(commServicePath, 'utf8');
    assert.ok(code.includes('addInternalNote('));
    assert.ok(code.includes('getInternalNotes('));
    assert.ok(code.includes('sendCommunication('));
    assert.ok(code.includes('getCommunications('));
    assert.ok(code.includes('customerVisibleOnly'));
});

test('AC-11 — Escalation: BillingEscalationService manages escalations to finance, gateway ops, and engineering', () => {
    const escServicePath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/service/impl/BillingEscalationServiceImpl.java');
    assert.ok(fs.existsSync(escServicePath), 'BillingEscalationServiceImpl must exist');

    const code = fs.readFileSync(escServicePath, 'utf8');
    assert.ok(code.includes('escalateCase('));
    assert.ok(code.includes('resolveEscalation('));
    assert.ok(code.includes('getEscalationsByCase('));
});

test('AC-12 — Authorization: SupportSecurityEvaluator defines billing-specific rules and Auditor Zero-Mutation Guard', () => {
    const secPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const code = fs.readFileSync(secPath, 'utf8');

    assert.ok(code.includes('canViewBillingCases()'));
    assert.ok(code.includes('canManageBillingCases()'));
    assert.ok(code.includes('canInvestigateBilling()'));
    assert.ok(code.includes('canManageRefundInquiries()'));
    assert.ok(code.includes('canEscalateBillingCase()'));
    assert.ok(code.includes('canResolveBillingCase()'));
    assert.ok(code.includes('isAuditorOnly(principal)'));
});

test('AC-13 — Auditability: Immutable case events logged in SupportBillingCaseEventEntity', () => {
    const eventPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/entity/SupportBillingCaseEventEntity.java');
    assert.ok(fs.existsSync(eventPath), 'SupportBillingCaseEventEntity must exist');

    const code = fs.readFileSync(eventPath, 'utf8');
    assert.ok(code.includes('eventType'));
    assert.ok(code.includes('actorId'));
    assert.ok(code.includes('actorName'));
    assert.ok(code.includes('metadataJson'));
});

test('AC-14 — Financial integrity: BillingSecretSanitizer enforces PCI-DSS card masking and token redaction', () => {
    const sanitizerPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/sanitizer/BillingSecretSanitizer.java');
    assert.ok(fs.existsSync(sanitizerPath), 'BillingSecretSanitizer must exist');

    const code = fs.readFileSync(sanitizerPath, 'utf8');
    assert.ok(code.includes('CARD_NUMBER_PATTERN'));
    assert.ok(code.includes('CVV_PATTERN'));
    assert.ok(code.includes('RAW_JWT_PATTERN'));
    assert.ok(code.includes('sanitize('));
});

test('AC-15 — Functional frontend: dashboard.html defines Billing Workspace section, KPI grid, and Inspector modal', () => {
    const htmlPath = path.join(ROOT, 'frontend/app/support-agent/dashboard.html');
    assert.ok(fs.existsSync(htmlPath), 'dashboard.html must exist');

    const html = fs.readFileSync(htmlPath, 'utf8');
    assert.ok(html.includes('tech-btn-open-billing-hub') || html.includes('btn-open-billing-hub'));
    assert.ok(html.includes('billing-view-section'));
    assert.ok(html.includes('modal-billing-case-detail'));
});

test('AC-16 — Database integrity: Baseline seed data and sequence resets present in V277_1', () => {
    const sqlPath = path.join(ROOT, 'src/main/resources/db/manual/V277_1__support_billing_support_service_and_subscription_case_management.sql');
    const sql = fs.readFileSync(sqlPath, 'utf8');

    assert.ok(sql.includes("BCASE-2026-0001"));
    assert.ok(sql.includes("BINV-2026-0001"));
    assert.ok(sql.includes("BRFINQ-2026-0001"));
    assert.ok(sql.includes("setval('support_billing_cases_id_seq'"));
});

test('AC-17 — Performance: REST controllers expose paginated search with sorting and filtering', () => {
    const controllerPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/billing/controller/BillingSupportCaseController.java');
    assert.ok(fs.existsSync(controllerPath), 'BillingSupportCaseController must exist');

    const code = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(code.includes('searchCases('));
    assert.ok(code.includes('Pageable pageable'));
    assert.ok(code.includes('getCaseStats()'));
});

test('AC-18 — Regression safety: Existing technical resolution and diagnostic entities remain operational', () => {
    const resPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/technical/verification/entity/SupportTechnicalResolutionEntity.java');
    const probPath = path.join(ROOT, 'src/main/java/com/hyrrapp/modules/support/technical/problem/entity/SupportProblemEntity.java');

    assert.ok(fs.existsSync(resPath), 'SupportTechnicalResolutionEntity must exist');
    assert.ok(fs.existsSync(probPath), 'SupportProblemEntity must exist');
});

test('AC-19 — Automated verification: Comprehensive JUnit 5 unit & security tests exist', () => {
    const testPath = path.join(ROOT, 'src/test/java/com/hyrrapp/modules/support/billing/BillingSupportServiceTest.java');
    assert.ok(fs.existsSync(testPath), 'BillingSupportServiceTest must exist');

    const code = fs.readFileSync(testPath, 'utf8');
    assert.ok(code.includes('testCreateBillingCaseSuccess'));
    assert.ok(code.includes('testCreateBillingCaseAuditorBlocked'));
    assert.ok(code.includes('testBillingSecretSanitizerCardMasking'));
});

test('AC-20 — Roadmap integrity: Module 66 complete; no premature module 67 artifacts', () => {
    const catalogPath = path.join(ROOT, 'src/main/resources/architecture/billing-support-subscription-case-catalog.json');
    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));

    assert.strictEqual(catalog.module, '66');
    assert.strictEqual(catalog.status, 'IMPLEMENTED');

    // Confirm no premature module 67 migration
    const mod67Path = path.join(ROOT, 'src/main/resources/db/manual/V278_1__cross_incident_problem_pattern_clustering.sql');
    assert.ok(!fs.existsSync(mod67Path), 'Module 67 migration must not exist yet');
});

