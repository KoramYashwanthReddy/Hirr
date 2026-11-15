import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('Module 17: Fine-Grained Authorization, Permission Policies & Access Enforcement', () => {

  it('Suite 1: UI DOM Structure and Component Verification', () => {
    const htmlPath = path.resolve('frontend/app/admin/authorization-governance/index.html');
    assert.strictEqual(fs.existsSync(htmlPath), true, 'index.html must exist');

    const html = fs.readFileSync(htmlPath, 'utf8');
    assert.strictEqual(html.includes('auth-gov-container'), true, 'Must include auth-gov-container');
    assert.strictEqual(html.includes('kpi-total-permissions'), true, 'Must include total permissions KPI');
    assert.strictEqual(html.includes('kpi-total-roles'), true, 'Must include total roles KPI');
    assert.strictEqual(html.includes('kpi-total-mappings'), true, 'Must include total mappings KPI');
    assert.strictEqual(html.includes('kpi-total-denials'), true, 'Must include total denials KPI');

    // Verify tabs
    assert.strictEqual(html.includes('data-tab="tab-overview"'), true, 'Must include overview tab');
    assert.strictEqual(html.includes('data-tab="tab-permissions"'), true, 'Must include permissions tab');
    assert.strictEqual(html.includes('data-tab="tab-matrix"'), true, 'Must include matrix tab');
    assert.strictEqual(html.includes('data-tab="tab-simulator"'), true, 'Must include simulator tab');
    assert.strictEqual(html.includes('data-tab="tab-denials"'), true, 'Must include denials tab');

    // Verify simulator form
    assert.strictEqual(html.includes('id="simulation-form"'), true, 'Must include simulation form');
    assert.strictEqual(html.includes('id="sim-role"'), true, 'Must include simulated role selector');
    assert.strictEqual(html.includes('id="sim-permission"'), true, 'Must include permission selector');
  });

  it('Suite 2: API Client and Catalog Fallback Governance', () => {
    const apiPath = path.resolve('frontend/app/admin/authorization-governance/api.js');
    assert.strictEqual(fs.existsSync(apiPath), true, 'api.js must exist');

    const apiCode = fs.readFileSync(apiPath, 'utf8');
    assert.strictEqual(apiCode.includes('AuthorizationGovernanceAPI'), true, 'Must export AuthorizationGovernanceAPI');
    assert.strictEqual(apiCode.includes('getSummary'), true, 'Must define getSummary');
    assert.strictEqual(apiCode.includes('getPermissions'), true, 'Must define getPermissions');
    assert.strictEqual(apiCode.includes('getRoleMatrix'), true, 'Must define getRoleMatrix');
    assert.strictEqual(apiCode.includes('getScopes'), true, 'Must define getScopes');
    assert.strictEqual(apiCode.includes('getRecentDenials'), true, 'Must define getRecentDenials');
    assert.strictEqual(apiCode.includes('simulate'), true, 'Must define simulate');
    assert.strictEqual(apiCode.includes('evictCache'), true, 'Must define evictCache');
    assert.strictEqual(apiCode.includes('support-authorization-policy-registry.json'), true, 'Must include resilient fallback to policy registry JSON');
  });

  it('Suite 3: Policy Registry Parity and Security Invariant Verification', () => {
    const jsonPath = path.resolve('src/main/resources/architecture/support-authorization-policy-registry.json');
    assert.strictEqual(fs.existsSync(jsonPath), true, 'policy registry JSON must exist');

    const registry = JSON.parse(fs.readFileSync(jsonPath, 'utf8'));
    assert.strictEqual(registry.module, '17', 'Module must be 17');
    assert.strictEqual(registry.policyModel.defaultDecision, 'DENY_BY_DEFAULT', 'Default decision must be DENY_BY_DEFAULT');
    assert.strictEqual(registry.policyModel.failClosedSemantics, true, 'Fail closed semantics must be true');
    assert.strictEqual(registry.summary.totalPermissions, 18, 'Total permissions count must be 18');
    assert.strictEqual(registry.summary.totalMappedRoles, 7, 'Total mapped roles count must be 7');
    assert.strictEqual(Array.isArray(registry.permissions), true, 'Permissions must be an array');
    assert.strictEqual(registry.permissions.length, 18, 'Must declare exactly 18 permissions');

    // Check critical identity manage permission
    const identityManage = registry.permissions.find(p => p.permissionId === 'support.identity.manage');
    assert.ok(identityManage, 'support.identity.manage permission must be present');
    assert.strictEqual(identityManage.sensitivity, 'CRITICAL', 'Identity manage must be classified CRITICAL');
    assert.strictEqual(identityManage.requiresAudit, true, 'Identity manage must require audit');
  });

  it('Suite 4: Admin Portal Navigation Integration', () => {
    const adminHtmlPath = path.resolve('frontend/app/admin/index.html');
    const adminHtml = fs.readFileSync(adminHtmlPath, 'utf8');

    assert.strictEqual(adminHtml.includes('id="nav-authorization-governance"'), true, 'Must have nav link in admin index.html');
    assert.strictEqual(adminHtml.includes('id="view-authorization-governance"'), true, 'Must have view container in admin index.html');
    assert.strictEqual(adminHtml.includes('authorization-governance/style.css'), true, 'Must link stylesheet in admin index.html');

    const adminScriptPath = path.resolve('frontend/app/admin/script.js');
    const adminScript = fs.readFileSync(adminScriptPath, 'utf8');
    assert.strictEqual(adminScript.includes('ensureAuthorizationGovernanceViewLoaded'), true, 'Must define view loader in admin script.js');
  });

  it('Suite 5: Security Architecture & Canonical Identity Invariant Checks', () => {
    const sqlPath = path.resolve('src/main/resources/db/manual/V233_1__support_authorization_and_permission_policies.sql');
    assert.strictEqual(fs.existsSync(sqlPath), true, 'V233_1 migration SQL must exist');

    const sql = fs.readFileSync(sqlPath, 'utf8');
    assert.strictEqual(sql.includes('support_permissions'), true, 'Must create support_permissions table');
    assert.strictEqual(sql.includes('support_role_permissions'), true, 'Must create support_role_permissions table');
    assert.strictEqual(sql.includes('support_access_denials'), true, 'Must create support_access_denials table');
    assert.strictEqual(sql.includes('uk_role_permission UNIQUE (role_code, permission_id)'), true, 'Must enforce unique constraint on role-permission mapping');
  });

});

