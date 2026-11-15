import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('Module 20: Company Tenant Isolation, Cross-Service Authorization & Security Boundary Verification', () => {

  it('Suite 1: UI DOM Structure and Component Verification', () => {
    const htmlPath = path.resolve('frontend/app/admin/tenant-isolation/index.html');
    assert.strictEqual(fs.existsSync(htmlPath), true, 'index.html must exist');

    const html = fs.readFileSync(htmlPath, 'utf8');
    assert.strictEqual(html.includes('tenant-iso-container'), true, 'Must include tenant-iso-container');
    assert.strictEqual(html.includes('kpi-status'), true, 'Must include boundary status KPI');
    assert.strictEqual(html.includes('kpi-policies'), true, 'Must include policies KPI');
    assert.strictEqual(html.includes('kpi-contracts'), true, 'Must include contracts KPI');
    assert.strictEqual(html.includes('kpi-violations'), true, 'Must include violations blocked KPI');

    // Verify tabs
    assert.strictEqual(html.includes('data-tab="tab-policies"'), true, 'Must include policies tab');
    assert.strictEqual(html.includes('data-tab="tab-contracts"'), true, 'Must include contracts tab');
    assert.strictEqual(html.includes('data-tab="tab-simulator"'), true, 'Must include simulator tab');
    assert.strictEqual(html.includes('data-tab="tab-audits"'), true, 'Must include audits tab');

    // Verify forms & simulator
    assert.strictEqual(html.includes('id="form-verify-boundary"'), true, 'Must include boundary verification form');
    assert.strictEqual(html.includes('id="sim-scenario"'), true, 'Must include scenario preset selector');
    assert.strictEqual(html.includes('id="inspector-stream"'), true, 'Must include inspector code stream');
  });

  it('Suite 2: API Client and Catalog Fallback Governance', () => {
    const apiPath = path.resolve('frontend/app/admin/tenant-isolation/api.js');
    assert.strictEqual(fs.existsSync(apiPath), true, 'api.js must exist');

    const apiCode = fs.readFileSync(apiPath, 'utf8');
    assert.strictEqual(apiCode.includes('TenantIsolationAPI'), true, 'Must export TenantIsolationAPI');
    assert.strictEqual(apiCode.includes('getSummary'), true, 'Must define getSummary');
    assert.strictEqual(apiCode.includes('getPolicies'), true, 'Must define getPolicies');
    assert.strictEqual(apiCode.includes('getContracts'), true, 'Must define getContracts');
    assert.strictEqual(apiCode.includes('getAudits'), true, 'Must define getAudits');
    assert.strictEqual(apiCode.includes('getKnownScopes'), true, 'Must define getKnownScopes');
    assert.strictEqual(apiCode.includes('verifyBoundary'), true, 'Must define verifyBoundary');
    assert.strictEqual(apiCode.includes('executeCrossServiceCall'), true, 'Must define executeCrossServiceCall');
    assert.strictEqual(apiCode.includes('tenant-security-boundary-catalog.json'), true, 'Must include fallback to tenant-security-boundary-catalog.json');
  });

  it('Suite 3: Machine-Readable Specification and Security Invariants Verification', () => {
    const jsonPath = path.resolve('src/main/resources/architecture/tenant-security-boundary-catalog.json');
    assert.strictEqual(fs.existsSync(jsonPath), true, 'tenant security catalog JSON must exist');

    const catalog = JSON.parse(fs.readFileSync(jsonPath, 'utf8'));
    assert.strictEqual(catalog.module, '20', 'Module must be 20');
    assert.strictEqual(catalog.summary.totalPolicies, 5, 'Must declare 5 policies');
    assert.strictEqual(catalog.summary.totalContracts, 4, 'Must declare 4 contracts');
    assert.strictEqual(Array.isArray(catalog.policies), true, 'policies must be an array');
    assert.strictEqual(catalog.policies.length, 5, 'Must contain 5 policies');
    assert.strictEqual(Array.isArray(catalog.crossServiceContracts), true, 'contracts must be an array');
    assert.strictEqual(catalog.crossServiceContracts.length, 4, 'Must contain 4 contracts');

    // Verify security guarantees
    assert.strictEqual(Array.isArray(catalog.securityGuarantees), true, 'securityGuarantees must be an array');
    assert.strictEqual(catalog.securityGuarantees.some(g => g.includes('Strict Company Tenant Isolation')), true, 'Must guarantee strict isolation');
    assert.strictEqual(catalog.securityGuarantees.some(g => g.includes('Anti-IDOR Ownership Verification')), true, 'Must guarantee anti-IDOR verification');
    assert.strictEqual(catalog.securityGuarantees.some(g => g.includes('Internal Module Boundary Contracts')), true, 'Must guarantee cross-service contracts');
    assert.strictEqual(catalog.securityGuarantees.some(g => g.includes('Tenant-Scoped Cache Key Namespacing')), true, 'Must guarantee cache namespacing');

    // Verify policies
    const idorPolicy = catalog.policies.find(p => p.policyId === 'POL-TEN-ANTI-IDOR');
    assert.ok(idorPolicy, 'POL-TEN-ANTI-IDOR must exist');
    assert.strictEqual(idorPolicy.enforcementMode, 'STRICT_ENFORCE');

    const cachePolicy = catalog.policies.find(p => p.policyId === 'POL-TEN-CACHE-NAMESPACING');
    assert.ok(cachePolicy, 'POL-TEN-CACHE-NAMESPACING must exist');
    assert.strictEqual(cachePolicy.domain, 'CACHING');
  });

  it('Suite 4: SQL Migration Schema and DDL Parity Verification', () => {
    const sqlPath = path.resolve('src/main/resources/db/manual/V236_1__tenant_isolation_and_cross_service_authorization.sql');
    assert.strictEqual(fs.existsSync(sqlPath), true, 'V236_1 migration SQL must exist');

    const sql = fs.readFileSync(sqlPath, 'utf8');
    assert.strictEqual(sql.includes('CREATE TABLE IF NOT EXISTS tenant_security_policies'), true, 'Must create tenant_security_policies');
    assert.strictEqual(sql.includes('CREATE TABLE IF NOT EXISTS cross_service_authorization_contracts'), true, 'Must create cross_service_authorization_contracts');
    assert.strictEqual(sql.includes('CREATE TABLE IF NOT EXISTS tenant_security_boundary_audits'), true, 'Must create tenant_security_boundary_audits');
    assert.strictEqual(sql.includes('enforcement_mode'), true, 'Policies must have enforcement_mode column');
    assert.strictEqual(sql.includes('signature_verification_required'), true, 'Contracts must have signature_verification_required');

    // Check schema.sql synchronization
    const schemaSql = fs.readFileSync(path.resolve('src/main/resources/db/schema.sql'), 'utf8');
    assert.strictEqual(schemaSql.includes('tenant_security_policies'), true, 'schema.sql must contain tenant_security_policies');
    assert.strictEqual(schemaSql.includes('cross_service_authorization_contracts'), true, 'schema.sql must contain cross_service_authorization_contracts');
    assert.strictEqual(schemaSql.includes('tenant_security_boundary_audits'), true, 'schema.sql must contain tenant_security_boundary_audits');
  });

  it('Suite 5: Admin Navigation and Module Wiring Verification', () => {
    const indexPath = path.resolve('frontend/app/admin/index.html');
    const indexHtml = fs.readFileSync(indexPath, 'utf8');

    assert.strictEqual(indexHtml.includes('/app/admin/tenant-isolation/style.css'), true, 'Must link tenant isolation stylesheet');
    assert.strictEqual(indexHtml.includes('id="nav-tenant-isolation"'), true, 'Must include nav item for tenant isolation');
    assert.strictEqual(indexHtml.includes('id="view-tenant-isolation"'), true, 'Must include view container for tenant isolation');
    assert.strictEqual(indexHtml.includes("'tenant-isolation': function()"), true, 'Must register view switcher function');

    const scriptPath = path.resolve('frontend/app/admin/script.js');
    const scriptJs = fs.readFileSync(scriptPath, 'utf8');
    assert.strictEqual(scriptJs.includes('ensureTenantIsolationViewLoaded'), true, 'Must define ensureTenantIsolationViewLoaded');
  });
});

