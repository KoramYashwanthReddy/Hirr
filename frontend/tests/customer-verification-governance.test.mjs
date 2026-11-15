import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('Module 19: Customer Identity Verification & Sensitive Operation Authorization', () => {

  it('Suite 1: UI DOM Structure and Component Verification', () => {
    const htmlPath = path.resolve('frontend/app/admin/customer-verification/index.html');
    assert.strictEqual(fs.existsSync(htmlPath), true, 'index.html must exist');

    const html = fs.readFileSync(htmlPath, 'utf8');
    assert.strictEqual(html.includes('verification-container'), true, 'Must include verification-container');
    assert.strictEqual(html.includes('kpi-policies'), true, 'Must include policies active KPI');
    assert.strictEqual(html.includes('kpi-challenges'), true, 'Must include live challenges KPI');
    assert.strictEqual(html.includes('kpi-consumed'), true, 'Must include consumed tokens KPI');
    assert.strictEqual(html.includes('kpi-abuse-blocks'), true, 'Must include replay & abuse blocks KPI');

    // Verify tabs
    assert.strictEqual(html.includes('data-tab="tab-policies"'), true, 'Must include policies tab');
    assert.strictEqual(html.includes('data-tab="tab-challenges"'), true, 'Must include challenges tab');
    assert.strictEqual(html.includes('data-tab="tab-console"'), true, 'Must include step-up console tab');
    assert.strictEqual(html.includes('data-tab="tab-audit"'), true, 'Must include audit tab');

    // Verify 3-step console forms
    assert.strictEqual(html.includes('id="form-initiate"'), true, 'Must include initiate challenge form');
    assert.strictEqual(html.includes('id="form-verify"'), true, 'Must include verify code form');
    assert.strictEqual(html.includes('id="form-execute"'), true, 'Must include execute sensitive operation form');
    assert.strictEqual(html.includes('id="console-stream"'), true, 'Must include console stream inspector');
  });

  it('Suite 2: API Client and Catalog Fallback Governance', () => {
    const apiPath = path.resolve('frontend/app/admin/customer-verification/api.js');
    assert.strictEqual(fs.existsSync(apiPath), true, 'api.js must exist');

    const apiCode = fs.readFileSync(apiPath, 'utf8');
    assert.strictEqual(apiCode.includes('CustomerVerificationAPI'), true, 'Must export CustomerVerificationAPI');
    assert.strictEqual(apiCode.includes('getSummary'), true, 'Must define getSummary');
    assert.strictEqual(apiCode.includes('getPolicies'), true, 'Must define getPolicies');
    assert.strictEqual(apiCode.includes('getChallenges'), true, 'Must define getChallenges');
    assert.strictEqual(apiCode.includes('getChallengeById'), true, 'Must define getChallengeById');
    assert.strictEqual(apiCode.includes('initiateChallenge'), true, 'Must define initiateChallenge');
    assert.strictEqual(apiCode.includes('verifyChallenge'), true, 'Must define verifyChallenge');
    assert.strictEqual(apiCode.includes('revokeChallenge'), true, 'Must define revokeChallenge');
    assert.strictEqual(apiCode.includes('executeSensitiveOperation'), true, 'Must define executeSensitiveOperation');
    assert.strictEqual(apiCode.includes('getAuditLogs'), true, 'Must define getAuditLogs');
    assert.strictEqual(apiCode.includes('customer-verification-policy-catalog.json'), true, 'Must include fallback to customer-verification-policy-catalog.json');
  });

  it('Suite 3: Machine-Readable Specification and Security Invariants Verification', () => {
    const jsonPath = path.resolve('src/main/resources/architecture/customer-verification-policy-catalog.json');
    assert.strictEqual(fs.existsSync(jsonPath), true, 'policy catalog JSON must exist');

    const catalog = JSON.parse(fs.readFileSync(jsonPath, 'utf8'));
    assert.strictEqual(catalog.module, '19', 'Module must be 19');
    assert.strictEqual(catalog.summary.totalPolicies, 5, 'Must have 5 policies in summary');
    assert.strictEqual(catalog.summary.activePolicies, 5, 'Must have 5 active policies in summary');
    assert.strictEqual(Array.isArray(catalog.policies), true, 'policies must be an array');
    assert.strictEqual(catalog.policies.length, 5, 'Must declare exactly 5 baseline policies');

    // Verify security guarantees
    assert.strictEqual(Array.isArray(catalog.securityGuarantees), true, 'securityGuarantees must be an array');
    assert.strictEqual(catalog.securityGuarantees.some(g => g.includes('Zero Plaintext Storage')), true, 'Must guarantee zero plaintext storage');
    assert.strictEqual(catalog.securityGuarantees.some(g => g.includes('Single-Use Atomic Consumption')), true, 'Must guarantee single-use atomic consumption');
    assert.strictEqual(catalog.securityGuarantees.some(g => g.includes('Purpose and Scope Binding')), true, 'Must guarantee purpose and scope binding');

    // Verify policies
    const emailPolicy = catalog.policies.find(p => p.policyId === 'POL-SEC-EMAIL-CHANGE');
    assert.ok(emailPolicy, 'POL-SEC-EMAIL-CHANGE must exist');
    assert.strictEqual(emailPolicy.operationId, 'account.email.change');
    assert.strictEqual(emailPolicy.riskLevel, 'CRITICAL');
    assert.strictEqual(emailPolicy.singleUseRequired, true);

    const refundPolicy = catalog.policies.find(p => p.policyId === 'POL-FIN-REFUND-APPROVAL');
    assert.ok(refundPolicy, 'POL-FIN-REFUND-APPROVAL must exist');
    assert.strictEqual(refundPolicy.operationId, 'billing.refund.approve');
    assert.strictEqual(refundPolicy.riskLevel, 'HIGH');
  });

  it('Suite 4: SQL Migration Schema and DDL Parity Verification', () => {
    const sqlPath = path.resolve('src/main/resources/db/manual/V235_1__customer_identity_verification_and_sensitive_operations.sql');
    assert.strictEqual(fs.existsSync(sqlPath), true, 'V235_1 migration SQL must exist');

    const sql = fs.readFileSync(sqlPath, 'utf8');
    assert.strictEqual(sql.includes('CREATE TABLE IF NOT EXISTS customer_verification_policies'), true, 'Must create customer_verification_policies');
    assert.strictEqual(sql.includes('CREATE TABLE IF NOT EXISTS customer_verification_challenges'), true, 'Must create customer_verification_challenges');
    assert.strictEqual(sql.includes('CREATE TABLE IF NOT EXISTS customer_verification_audit_log'), true, 'Must create customer_verification_audit_log');
    assert.strictEqual(sql.includes('hashed_verifier'), true, 'Challenges table must store hashed_verifier');
    assert.strictEqual(sql.includes('salt'), true, 'Challenges table must store salt');
    assert.strictEqual(sql.includes('version BIGINT NOT NULL DEFAULT 0'), true, 'Challenges table must support optimistic locking version');

    // Check schema.sql synchronization
    const schemaSql = fs.readFileSync(path.resolve('src/main/resources/db/schema.sql'), 'utf8');
    assert.strictEqual(schemaSql.includes('customer_verification_policies'), true, 'schema.sql must contain customer_verification_policies');
    assert.strictEqual(schemaSql.includes('customer_verification_challenges'), true, 'schema.sql must contain customer_verification_challenges');
    assert.strictEqual(schemaSql.includes('customer_verification_audit_log'), true, 'schema.sql must contain customer_verification_audit_log');
  });

  it('Suite 5: Admin Navigation and Module Wiring Verification', () => {
    const indexPath = path.resolve('frontend/app/admin/index.html');
    const indexHtml = fs.readFileSync(indexPath, 'utf8');

    assert.strictEqual(indexHtml.includes('/app/admin/customer-verification/style.css'), true, 'Must link customer verification stylesheet');
    assert.strictEqual(indexHtml.includes('id="nav-customer-verification"'), true, 'Must include nav item for customer verification');
    assert.strictEqual(indexHtml.includes('id="view-customer-verification"'), true, 'Must include view container for customer verification');
    assert.strictEqual(indexHtml.includes("'customer-verification': function()"), true, 'Must register view switcher function');

    const scriptPath = path.resolve('frontend/app/admin/script.js');
    const scriptJs = fs.readFileSync(scriptPath, 'utf8');
    assert.strictEqual(scriptJs.includes('ensureCustomerVerificationViewLoaded'), true, 'Must define ensureCustomerVerificationViewLoaded');
  });
});

