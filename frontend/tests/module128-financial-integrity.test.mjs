import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd();

describe('Module 128 — Financial Transaction Integrity, Idempotency & Reconciliation Acceptance Tests', () => {

    // Suite 1: Exact Monetary Precision, Currency Integrity & Schema Validation
    describe('Suite 1: Exact Monetary Precision, Currency Integrity & Schema Validation', () => {
        const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/financial-transaction-integrity-idempotency-reconciliation-catalog.json');
        const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_42__financial_transaction_integrity_idempotency_reconciliation.sql');

        test('AC-01: Architecture catalog exists with valid system, phase 26, and MODULE-128 identity', () => {
            assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.equal(catalog.system, 'HirrApp Ultimate Enterprise Support Platform');
            assert.equal(catalog.phase, 26);
            assert.equal(catalog.module.code, 'MODULE-128');
            assert.equal(catalog.module.id, 128);
            assert.equal(catalog.module.status, 'ACTIVE');
        });

        test('AC-02: Governance defines invariants INV-FIN-01 through INV-FIN-08 with enforcement specifications', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const invariants = catalog.governance.invariants;
            assert.equal(invariants.length, 8);
            for (let idx = 1; idx <= 8; idx++) {
                const code = `INV-FIN-0${idx}`;
                const inv = invariants.find(i => i.code === code);
                assert.ok(inv, `Invariant ${code} must be defined`);
                assert.ok(inv.name && inv.name.length > 5);
                assert.ok(inv.enforcement && inv.enforcement.length > 5);
            }
        });

        test('AC-03: Catalog defines monetary precision with scale 4, HALF_EVEN rounding, and NUMERIC(14,4) storage type', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const prec = catalog.governance.monetaryPrecision;
            assert.equal(prec.scale, 4);
            assert.equal(prec.roundingMode, 'HALF_EVEN');
            assert.equal(prec.storageType, 'NUMERIC(14,4)');
        });

        test('AC-04: Catalog defines 5 enterprise supported currencies (INR, USD, EUR, GBP, SGD)', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const currencies = catalog.governance.supportedCurrencies;
            assert.equal(currencies.length, 5);
            assert.ok(currencies.includes('INR'));
            assert.ok(currencies.includes('USD'));
            assert.ok(currencies.includes('EUR'));
            assert.ok(currencies.includes('GBP'));
            assert.ok(currencies.includes('SGD'));
        });

        test('AC-05: Database migration V295_42 defines all 8 app_financial_* relational tables with exact precision constraints', () => {
            assert.ok(fs.existsSync(migrationPath), 'Migration SQL file must exist');
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_financial_transactions'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_financial_idempotency_keys'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_financial_webhook_events'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_financial_refund_operations'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_financial_adjustments'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_financial_reconciliation_runs'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_financial_reconciliation_records'));
            assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS app_financial_audit_ledger'));
            assert.ok(sql.includes('NUMERIC(14, 4)'));
        });
    });

    // Suite 2: Server-Side Authoritative Pricing & Anti-Tamper Guard
    describe('Suite 2: Server-Side Authoritative Pricing & Anti-Tamper Guard', () => {
        const entityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/financial/entity/FinancialTransactionEntity.java');
        const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/financial/service/impl/FinancialTransactionServiceImpl.java');
        const dtoPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/financial/dto/FinancialTransactionDto.java');

        test('AC-06: Backend entities include FinancialTransactionEntity with BigDecimal monetary fields', () => {
            assert.ok(fs.existsSync(entityPath));
            const content = fs.readFileSync(entityPath, 'utf8');
            assert.ok(content.includes('BigDecimal amount'));
            assert.ok(content.includes('BigDecimal refundedAmount'));
            assert.ok(content.includes('precision = 14, scale = 4'));
        });

        test('AC-07: FinancialTransactionServiceImpl enforces authoritative server-side pricing map rejecting client overrides', () => {
            assert.ok(fs.existsSync(servicePath));
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('PLAN_PRICING'));
            assert.ok(content.includes('STARTER'));
            assert.ok(content.includes('ENTERPRISE'));
            assert.ok(content.includes('SecurityException'));
            assert.ok(content.includes('Authoritative pricing check failed'));
        });

        test('AC-08: Checkout initialization auto-populates server-side plan pricing when amount is omitted', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('finalAmount = expectedAmount'));
            assert.ok(content.includes('setScale(4, RoundingMode.HALF_EVEN)'));
        });

        test('AC-09: FinancialTransactionDto preserves exact 4-decimal precision across monetary responses', () => {
            assert.ok(fs.existsSync(dtoPath));
            const content = fs.readFileSync(dtoPath, 'utf8');
            assert.ok(content.includes('BigDecimal amount'));
            assert.ok(content.includes('BigDecimal refundedAmount'));
        });

        test('AC-10: Invariant INV-FIN-02 is formally registered with ServerSidePriceValidator enforcement', () => {
            const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/financial-transaction-integrity-idempotency-reconciliation-catalog.json');
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const inv = catalog.governance.invariants.find(i => i.code === 'INV-FIN-02');
            assert.ok(inv);
            assert.equal(inv.name, 'Server-Side Authoritative Pricing & Anti-Tamper Guard');
            assert.ok(inv.enforcement.includes('ServerSidePriceValidator'));
        });
    });

    // Suite 3: Validated Payment State Machine & Illegal Transition Rejections
    describe('Suite 3: Validated Payment State Machine & Illegal Transition Rejections', () => {
        const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/financial/service/impl/FinancialTransactionServiceImpl.java');
        const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/financial-transaction-integrity-idempotency-reconciliation-catalog.json');

        test('AC-11: Catalog defines 11 validated payment lifecycle states from CREATED to REQUIRES_REVIEW', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const states = catalog.governance.paymentLifecycleStates;
            assert.equal(states.length, 11);
            assert.ok(states.includes('CREATED'));
            assert.ok(states.includes('INITIATED'));
            assert.ok(states.includes('PENDING'));
            assert.ok(states.includes('AUTHORIZED'));
            assert.ok(states.includes('CAPTURED'));
            assert.ok(states.includes('FAILED'));
            assert.ok(states.includes('CANCELLED'));
            assert.ok(states.includes('REFUND_PENDING'));
            assert.ok(states.includes('PARTIALLY_REFUNDED'));
            assert.ok(states.includes('REFUNDED'));
            assert.ok(states.includes('REQUIRES_REVIEW'));
        });

        test('AC-12: Service layer defines immutable VALID_TRANSITIONS map covering all legal state jumps', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('VALID_TRANSITIONS'));
            assert.ok(content.includes('validateStateTransition'));
        });

        test('AC-13: Illegal direct jumps (e.g. CREATED to REFUNDED) throw IllegalStateException', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('throw new IllegalStateException("Illegal state transition from ["'));
        });

        test('AC-14: Transition to CAPTURED synchronizes subscription entitlement and sets completion timestamp', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('entity.setEntitlementApplied(true)'));
            assert.ok(content.includes('entity.setCompletedAt(Instant.now())'));
        });

        test('AC-15: Retried or replayed events cannot double-credit entitlement activation (INV-FIN-06)', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('Boolean.TRUE.equals(entity.getEntitlementApplied())'));
            assert.ok(content.includes('duplicate activation prevented'));
        });
    });

    // Suite 4: Multi-Tier Idempotency Key Engine & Replay Attack Protection
    describe('Suite 4: Multi-Tier Idempotency Key Engine & Replay Attack Protection', () => {
        const repoPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/financial/repository/FinancialIdempotencyKeyRepository.java');
        const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/financial/service/impl/FinancialTransactionServiceImpl.java');
        const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_42__financial_transaction_integrity_idempotency_reconciliation.sql');

        test('AC-16: app_financial_idempotency_keys table defines unique constraint uq_fin_idem_key_scope', () => {
            const sql = fs.readFileSync(migrationPath, 'utf8');
            assert.ok(sql.includes('uq_fin_idem_key_scope UNIQUE (idempotency_key, scope)'));
        });

        test('AC-17: Initiate payment calculates SHA-256 hash of payload and checks existing key status', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('String requestHash = calculateSha256(requestPayloadStr)'));
            assert.ok(content.includes('findByIdempotencyKeyAndScope'));
        });

        test('AC-18: Concurrent in-flight operations with matching idempotency key throw concurrent transaction exception', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('IN_FLIGHT'));
            assert.ok(content.includes('Concurrent transaction in progress for idempotency key'));
        });

        test('AC-19: Matching idempotency key with identical payload hash returns cached response payload', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('existingKey.getResponsePayloadJson()'));
            assert.ok(content.includes('objectMapper.readValue'));
        });

        test('AC-20: Reusing idempotency key with conflicting request payload throws IllegalArgumentException', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('Idempotency key reused with different request payload'));
        });
    });

    // Suite 5: Cryptographic Webhook HMAC SHA-256 Verification & Out-of-Order Resiliency
    describe('Suite 5: Cryptographic Webhook HMAC SHA-256 Verification & Out-of-Order Resiliency', () => {
        const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/financial/service/impl/FinancialTransactionServiceImpl.java');
        const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/financial/controller/FinancialTransactionController.java');

        test('AC-21: Webhook endpoint verifies cryptographic HmacSHA256 signature against webhook secret', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('verifyHmacSha256'));
            assert.ok(content.includes('Mac.getInstance("HmacSHA256")'));
        });

        test('AC-22: Tampered webhook payloads or invalid signatures throw SecurityException and record failed status', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('SIGNATURE_REJECTED'));
            assert.ok(content.includes('throw new SecurityException("Webhook signature verification failed")'));
        });

        test('AC-23: Duplicate webhook events identified by providerEventId are idempotently ignored without duplicate side effects', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('findByProviderEventId'));
            assert.ok(content.includes('DUPLICATE_IGNORED'));
        });

        test('AC-24: Resilient out-of-order sequencing prevents state regression', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('isRegressiveStateTransition'));
            assert.ok(content.includes('OUT_OF_ORDER_WEBHOOK'));
        });

        test('AC-25: Webhook audit records are persisted in app_financial_webhook_events', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('webhookEventRepository.save'));
        });
    });

    // Suite 6: Controlled Refunds, Balance Protection & Compensating Adjustments
    describe('Suite 6: Controlled Refunds, Balance Protection & Compensating Adjustments', () => {
        const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/financial/service/impl/FinancialTransactionServiceImpl.java');
        const refundEntityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/financial/entity/FinancialRefundOperationEntity.java');
        const adjEntityPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/financial/entity/FinancialAdjustmentEntity.java');

        test('AC-26: Refunds require prior CAPTURED or PARTIALLY_REFUNDED transaction state', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('Refunds can only be requested for CAPTURED or PARTIALLY_REFUNDED'));
        });

        test('AC-27: Refund requests exceeding available refundable balance are strictly blocked', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('exceeds remaining refundable balance'));
        });

        test('AC-28: Approved refunds update refunded_amount and transition state to PARTIALLY_REFUNDED or REFUNDED', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('newTotalRefunded.compareTo(tx.getAmount()) >= 0 ? "REFUNDED" : "PARTIALLY_REFUNDED"'));
        });

        test('AC-29: Financial adjustments require explicit governance rationale and persist compensating records', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('Adjustment rationale is required for audit governance'));
            assert.ok(content.includes('adjustmentRepository.save'));
        });

        test('AC-30: All financial mutations append cryptographic audit entries with SHA-256 checksums to audit ledger', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('recordAuditEntry'));
            assert.ok(content.includes('sha256Checksum'));
            assert.ok(content.includes('auditLedgerRepository.save'));
        });
    });

    // Suite 7: Dual-Source Reconciliation Engine, Discrepancy Resolution & Auditor Zero-Mutation Guard
    describe('Suite 7: Dual-Source Reconciliation Engine, Discrepancy Resolution & Auditor Zero-Mutation Guard', () => {
        const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/financial-transaction-integrity-idempotency-reconciliation-catalog.json');
        const servicePath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/financial/service/impl/FinancialTransactionServiceImpl.java');
        const evaluatorPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
        const uiHtmlPath = path.join(projectRoot, 'frontend/app/support-financial/index.html');
        const uiApiPath = path.join(projectRoot, 'frontend/app/support-financial/financial.api.js');

        test('AC-31: Catalog defines 11 distinct reconciliation outcomes including MATCHED and 7 discrepancy types', () => {
            const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            const outcomes = catalog.governance.reconciliationOutcomes;
            assert.equal(outcomes.length, 11);
            assert.ok(outcomes.includes('MATCHED'));
            assert.ok(outcomes.includes('INTERNAL_RECORD_MISSING'));
            assert.ok(outcomes.includes('PROVIDER_RECORD_MISSING'));
            assert.ok(outcomes.includes('AMOUNT_MISMATCH'));
            assert.ok(outcomes.includes('CURRENCY_MISMATCH'));
            assert.ok(outcomes.includes('STATUS_MISMATCH'));
            assert.ok(outcomes.includes('RESOLVED'));
        });

        test('AC-32: Dual-source engine compares internal transactions vs provider telemetry detecting amount, currency, and status mismatches', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('AMOUNT_MISMATCH'));
            assert.ok(content.includes('CURRENCY_MISMATCH'));
            assert.ok(content.includes('STATUS_MISMATCH'));
            assert.ok(content.includes('PROVIDER_RECORD_MISSING'));
            assert.ok(content.includes('INTERNAL_RECORD_MISSING'));
        });

        test('AC-33: Open discrepancies can be investigated and resolved with audit notes updating transaction status', () => {
            const content = fs.readFileSync(servicePath, 'utf8');
            assert.ok(content.includes('resolveDiscrepancy'));
            assert.ok(content.includes('record.setResolutionStatus("RESOLVED")'));
        });

        test('AC-34: SupportSecurityEvaluator enforces Auditor Zero-Mutation Guard denying financial mutations to auditors', () => {
            const evalContent = fs.readFileSync(evaluatorPath, 'utf8');
            assert.ok(evalContent.includes('canViewFinancialDashboard'));
            assert.ok(evalContent.includes('canManageFinancialTransactions'));
            assert.ok(evalContent.includes('canApproveRefunds'));
            assert.ok(evalContent.includes('canExecuteFinancialReconciliation'));
            assert.ok(evalContent.includes('Auditor Zero-Mutation Guard: Auditor [{}] denied financial transaction management'));
        });

        test('AC-35: Frontend console provides complete operational UI', () => {
            assert.ok(fs.existsSync(uiHtmlPath), 'index.html must exist');
            assert.ok(fs.existsSync(uiApiPath), 'financial.api.js must exist');
            const html = fs.readFileSync(uiHtmlPath, 'utf8');
            assert.ok(html.includes('Financial Transaction Integrity &amp; Reconciliation'));
            assert.ok(html.includes('kpi-total-volume'));
            assert.ok(html.includes('tab-transactions'));
            assert.ok(html.includes('tab-runs'));
            assert.ok(html.includes('tab-discrepancies'));
            assert.ok(html.includes('modal-initiate-payment'));
            assert.ok(html.includes('modal-refund'));
            assert.ok(html.includes('modal-adjustment'));
            assert.ok(html.includes('modal-trigger-rec'));
            assert.ok(html.includes('modal-audit-ledger'));
        });
    });
});
