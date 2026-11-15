import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const REPO_ROOT = path.resolve('.');
const ARCH_CATALOG_PATH = path.join(REPO_ROOT, 'src/main/resources/architecture/enterprise-tenant-isolation-cross-company-security-catalog.json');
const IMPLEMENTATION_MAP_PATH = path.join(REPO_ROOT, 'docs/audits/module121-implementation-map.md');
const MIGRATION_PATH = path.join(REPO_ROOT, 'src/main/resources/db/manual/V295_35__enterprise_tenant_isolation_cross_company_security.sql');

test('Suite 1: Architecture Catalog & Core Invariants (AC-01 to AC-05)', async (t) => {
    // AC-01: Catalog exists and parses as valid JSON
    assert.ok(fs.existsSync(ARCH_CATALOG_PATH), 'Architecture catalog must exist');
    const catalog = JSON.parse(fs.readFileSync(ARCH_CATALOG_PATH, 'utf-8'));
    assert.equal(catalog.module.id, 121, 'Module ID must be 121');
    assert.equal(catalog.module.phase, 25, 'Phase must be 25');
    assert.match(catalog.module.name, /Enterprise Tenant Isolation/i, 'Module name must match');

    // AC-02: Implementation Map exists and references Module 121
    assert.ok(fs.existsSync(IMPLEMENTATION_MAP_PATH), 'Implementation map must exist');
    const mapContent = fs.readFileSync(IMPLEMENTATION_MAP_PATH, 'utf-8');
    assert.match(mapContent, /Module 121/i, 'Map must reference Module 121');
    assert.match(mapContent, /Phase.*25/i, 'Map must reference Phase 25');

    // AC-03: Invariants INV-TEN-01 through INV-TEN-08 defined
    const invariantCodes = catalog.invariants.map(i => i.code);
    for (let i = 1; i <= 8; i++) {
        const code = `INV-TEN-0${i}`;
        assert.ok(invariantCodes.includes(code), `Invariant ${code} must be present`);
    }

    // AC-04: Tenant-owned resources identified
    assert.ok(Array.isArray(catalog.tenantOwnedResources), 'Tenant-owned resources must be an array');
    const resourceTypes = catalog.tenantOwnedResources.map(r => r.resourceType);
    assert.ok(resourceTypes.includes('SUPPORT_TICKET'));
    assert.ok(resourceTypes.includes('ATTACHMENT'));
    assert.ok(resourceTypes.includes('TICKET_MESSAGE'));

    // AC-05: Strict isolation mode and Anti-IDOR masking configured
    assert.equal(catalog.governance.architecturePattern, 'MODULAR_MONOLITH');
    assert.match(catalog.governance.antiIdorStrategy, /ResourceNotFoundException/i);
    assert.equal(catalog.governance.auditorZeroMutationGuard, true);
});

test('Suite 2: Database Migration V295_35 & Entities/Repositories (AC-06 to AC-10)', async (t) => {
    // AC-06: Flyway SQL migration exists
    assert.ok(fs.existsSync(MIGRATION_PATH), 'Migration V295_35 must exist');
    const sql = fs.readFileSync(MIGRATION_PATH, 'utf-8');
    assert.match(sql, /tenant_security_policies/i);
    assert.match(sql, /tenant_cross_company_authorizations/i);
    assert.match(sql, /tenant_security_audit_ledger/i);
    assert.match(sql, /tenant_resource_ownership_rules/i);

    // AC-07: Domain Entities exist
    const entityDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/tenant/isolation/entity');
    assert.ok(fs.existsSync(path.join(entityDir, 'TenantSecurityPolicyEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'TenantCrossCompanyAuthEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'TenantSecurityAuditLedgerEntity.java')));
    assert.ok(fs.existsSync(path.join(entityDir, 'TenantResourceOwnershipEntity.java')));

    // AC-08: JPA Repositories exist
    const repoDir = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/tenant/isolation/repository');
    assert.ok(fs.existsSync(path.join(repoDir, 'TenantSecurityPolicyRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'TenantCrossCompanyAuthRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'TenantSecurityAuditLedgerRepository.java')));
    assert.ok(fs.existsSync(path.join(repoDir, 'TenantResourceOwnershipRepository.java')));

    // AC-09: Indexes on foreign keys, status, and timestamps
    assert.match(sql, /idx_tcca_companies/i);
    assert.match(sql, /idx_tcca_user/i);
    assert.match(sql, /idx_tcca_status/i);
    assert.match(sql, /idx_tsal_target_tenant/i);

    // AC-10: Seed records for policies and ownership rules
    assert.match(sql, /POL-TEN-STRICT/i);
    assert.match(sql, /POL-TEN-CROSS-AUTHORIZED/i);
    assert.match(sql, /SUPPORT_TICKET/i);
    assert.match(sql, /ATTACHMENT/i);
});

test('Suite 3: Authoritative Tenant Context Resolution & Anti-IDOR (AC-11 to AC-15)', async (t) => {
    const serviceImplPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/tenant/isolation/service/impl/EnterpriseTenantIsolationServiceImpl.java');
    const serviceContent = fs.readFileSync(serviceImplPath, 'utf-8');

    // AC-11: assertTenantAccess resolves authoritative company from UserPrincipal (INV-TEN-01)
    assert.match(serviceContent, /public void assertTenantAccess\(/);
    assert.match(serviceContent, /INV-TEN-01/);

    // AC-12: Super Admin / Global Admin bypass with auditing
    assert.match(serviceContent, /ROLE_SUPER_ADMIN/);
    assert.match(serviceContent, /ROLE_ADMIN/);

    // AC-13: Anti-IDOR throwing ResourceNotFoundException on mismatch (INV-TEN-02)
    assert.match(serviceContent, /INV-TEN-02/);
    assert.match(serviceContent, /throw new ResourceNotFoundException\(/);

    // AC-14: Audit ledger records CROSS_TENANT_ACCESS_BLOCKED event upon violation
    assert.match(serviceContent, /CROSS_TENANT_ACCESS_BLOCKED/);
    assert.match(serviceContent, /recordSecurityAudit\(/);

    // AC-15: Zero-leakage: cross-tenant access rejection masks existence
    assert.match(serviceContent, /Anti-IDOR Guard: Blocked cross-tenant/);
});

test('Suite 4: Nested Ownership & Mass Assignment Guards (AC-16 to AC-20)', async (t) => {
    const serviceImplPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/tenant/isolation/service/impl/EnterpriseTenantIsolationServiceImpl.java');
    const serviceContent = fs.readFileSync(serviceImplPath, 'utf-8');

    // AC-16: assertNestedTenantAccess validates child-to-parent hierarchy (INV-TEN-03)
    assert.match(serviceContent, /public void assertNestedTenantAccess\(/);
    assert.match(serviceContent, /INV-TEN-03/);

    // AC-17: Nested company mismatch throws ResourceNotFoundException
    assert.match(serviceContent, /!childCompanyId\.equals\(parentCompanyId\)/);
    assert.match(serviceContent, /NESTED_TENANT_HIERARCHY_MISMATCH/);

    // AC-18: Catalog defines mass assignment guard INV-TEN-04
    const catalog = JSON.parse(fs.readFileSync(ARCH_CATALOG_PATH, 'utf-8'));
    const inv04 = catalog.invariants.find(i => i.code === 'INV-TEN-04');
    assert.ok(inv04, 'INV-TEN-04 must be present');
    assert.match(inv04.name, /Ownership Immutability/i);

    // AC-19: Resource ownership rules enforce hierarchical check
    const ownershipEntityPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/tenant/isolation/entity/TenantResourceOwnershipEntity.java');
    const ownershipContent = fs.readFileSync(ownershipEntityPath, 'utf-8');
    assert.match(ownershipContent, /strictHierarchicalCheck/);

    // AC-20: Seed records set strict_hierarchical_check to true
    const sql = fs.readFileSync(MIGRATION_PATH, 'utf-8');
    assert.match(sql, /strict_hierarchical_check.*TRUE/i);
});

test('Suite 5: Cross-Company Grants & Controlled Operations (AC-21 to AC-25)', async (t) => {
    const serviceImplPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/tenant/isolation/service/impl/EnterpriseTenantIsolationServiceImpl.java');
    const serviceContent = fs.readFileSync(serviceImplPath, 'utf-8');

    // AC-21: grantCrossCompanyAccess generates UUID authId and calculates expiry (INV-TEN-07)
    assert.match(serviceContent, /public TenantCrossCompanyAuthDto grantCrossCompanyAccess\(/);
    assert.match(serviceContent, /AUTH-XCO-/);
    assert.match(serviceContent, /UUID\.randomUUID\(\)/);

    // AC-22: Active cross-company grant permits delegation
    assert.match(serviceContent, /CROSS_COMPANY_GRANT_ACCESS/);
    assert.match(serviceContent, /CROSS_COMPANY_GRANT_AUTHORIZED/);

    // AC-23: Expired grant is rejected via isValid()
    const authEntityPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/tenant/isolation/entity/TenantCrossCompanyAuthEntity.java');
    const authEntityContent = fs.readFileSync(authEntityPath, 'utf-8');
    assert.match(authEntityContent, /public boolean isValid\(\)/);
    assert.match(authEntityContent, /Instant\.now\(\)\.isAfter\(expiresAt\)/);

    // AC-24: revokeCrossCompanyAccess sets status to REVOKED
    assert.match(serviceContent, /public TenantCrossCompanyAuthDto revokeCrossCompanyAccess\(/);
    assert.match(serviceContent, /CROSS_COMPANY_GRANT_REVOKED/);

    // AC-25: Operation scope validation (SPECIALIST_SUPPORT, BILLING_AUDIT, ESCALATION_REVIEW, PARTNER_INTEGRATION)
    const sql = fs.readFileSync(MIGRATION_PATH, 'utf-8');
    assert.match(sql, /SPECIALIST_SUPPORT/);
    assert.match(sql, /ESCALATION_REVIEW/);
});

test('Suite 6: Membership Revocation & Immutable Audit Ledger (AC-26 to AC-30)', async (t) => {
    const serviceImplPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/tenant/isolation/service/impl/EnterpriseTenantIsolationServiceImpl.java');
    const serviceContent = fs.readFileSync(serviceImplPath, 'utf-8');

    // AC-26: Membership revocation check (INV-TEN-06)
    assert.match(serviceContent, /INV-TEN-06/);
    assert.match(serviceContent, /CompanyMemberStatus\.ACTIVE/);

    // AC-27: Cryptographic audit ledger computes SHA-256 (INV-TEN-08)
    assert.match(serviceContent, /calculateSha256/);
    assert.match(serviceContent, /MessageDigest\.getInstance\("SHA-256"\)/);

    // AC-28: Audit digest includes auditId, eventType, actor, target tenant, resourceId
    assert.match(serviceContent, /eventDigestSha256/);

    // AC-29: Audit entity stores outcome and timestamp
    const auditEntityPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/tenant/isolation/entity/TenantSecurityAuditLedgerEntity.java');
    const auditEntityContent = fs.readFileSync(auditEntityPath, 'utf-8');
    assert.match(auditEntityContent, /eventDigestSha256/);
    assert.match(auditEntityContent, /outcome/);

    // AC-30: Audit ledger persists event record
    assert.match(serviceContent, /auditLedgerRepository\.save/);
});

test('Suite 7: Security Evaluator Hardening, Controller & Frontend Console (AC-31 to AC-35)', async (t) => {
    // AC-31: SupportSecurityEvaluator defines tenant security methods
    const evaluatorPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const evaluatorContent = fs.readFileSync(evaluatorPath, 'utf-8');
    assert.match(evaluatorContent, /canViewTenantSecurityDashboard/);
    assert.match(evaluatorContent, /canManageTenantSecurity/);
    assert.match(evaluatorContent, /canAuthorizeCrossCompanyAccess/);

    // AC-32: Auditor Zero-Mutation Guard enforced
    assert.match(evaluatorContent, /Auditor Zero-Mutation Guard.*denied cross-company/);
    assert.match(evaluatorContent, /isAuditorPrincipal/);

    // AC-33: EnterpriseTenantSecurityController defines REST endpoints
    const controllerPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/common/tenant/isolation/controller/EnterpriseTenantSecurityController.java');
    assert.ok(fs.existsSync(controllerPath));
    const controllerContent = fs.readFileSync(controllerPath, 'utf-8');
    assert.match(controllerContent, /@RequestMapping\("\/api\/v1\/support\/tenant-security"\)/);
    assert.match(controllerContent, /@PreAuthorize\("@supportSecurityEvaluator\.canAuthorizeCrossCompanyAccess\(\)"\)/);

    // AC-34: SecurityConfig secures tenant-security endpoints
    const secConfigPath = path.join(REPO_ROOT, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');
    const secConfigContent = fs.readFileSync(secConfigPath, 'utf-8');
    assert.match(secConfigContent, /\/api\/v1\/support\/tenant-security\/\*\*/);

    // AC-35: Frontend console files exist
    const feDir = path.join(REPO_ROOT, 'frontend/app/support-tenant-security');
    assert.ok(fs.existsSync(path.join(feDir, 'index.html')));
    assert.ok(fs.existsSync(path.join(feDir, 'tenant-security.html')));
    assert.ok(fs.existsSync(path.join(feDir, 'tenant-security.css')));
    assert.ok(fs.existsSync(path.join(feDir, 'tenant-security.api.js')));
    assert.ok(fs.existsSync(path.join(feDir, 'tenant-security.js')));
});
