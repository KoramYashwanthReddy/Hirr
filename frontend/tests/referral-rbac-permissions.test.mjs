import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const projectRoot = path.resolve(__dirname, '..', '..');

describe('Module 05: Referral Role-Based Access Control & Permission Matrix Tests', () => {

    test('Canonical permission catalogue contains 23 permissions following REFERRAL_<RESOURCE>_<ACTION>', async () => {
        const { FALLBACK_PERMISSION_OVERVIEW } = await import('../app/admin/referral/permissions.js');

        assert.equal(FALLBACK_PERMISSION_OVERVIEW.moduleId, 'MOD-05');
        assert.equal(FALLBACK_PERMISSION_OVERVIEW.totalPermissions, 23);
        assert.equal(FALLBACK_PERMISSION_OVERVIEW.permissions.length, 23);

        for (const perm of FALLBACK_PERMISSION_OVERVIEW.permissions) {
            assert.match(perm.code, /^REFERRAL_[A-Z_]+$/, `Permission ${perm.code} must start with REFERRAL_`);
            assert.ok(['PLATFORM', 'COMPANY', 'PERSONAL', 'AUTHENTICATED'].includes(perm.scope));
        }
    });

    test('Role mappings define 4 platform roles and 5 company roles with strict separation', async () => {
        const { FALLBACK_PERMISSION_OVERVIEW } = await import('../app/admin/referral/permissions.js');

        const roles = FALLBACK_PERMISSION_OVERVIEW.roleMappings;
        assert.equal(roles.length, 9);

        const platformRoles = roles.filter(r => r.roleType === 'PLATFORM').map(r => r.roleName);
        const companyRoles = roles.filter(r => r.roleType === 'COMPANY').map(r => r.roleName);

        assert.deepEqual(platformRoles, ['SUPER_ADMIN', 'ADMIN', 'MODERATOR', 'USER']);
        assert.deepEqual(companyRoles, ['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER']);

        // Company roles must never have platform diagnostics access
        for (const r of roles.filter(r => r.roleType === 'COMPANY')) {
            assert.equal(r.canAccessPlatformDiagnostics, false, `${r.roleName} must not have platform diagnostics access`);
            assert.equal(r.requiresActiveCompanyMembership, true, `${r.roleName} must require active company membership`);
        }
    });

    test('Privilege escalation prevention: COMPANY_OWNER cannot access PLATFORM permissions', async () => {
        const { evaluateSimulatedAccessLocal } = await import('../app/admin/referral/permissions.js');

        const res = evaluateSimulatedAccessLocal({
            permissionCode: 'REFERRAL_SYSTEM_CONFIGURE',
            simulatedPlatformRole: 'USER',
            simulatedCompanyRole: 'COMPANY_OWNER',
            companyId: 101,
            simulatedCompanyMemberActive: true
        });

        assert.equal(res.allowed, false);
        assert.equal(res.decisionCode, 'REF_ERR_ACCESS_DENIED');
        assert.equal(res.ruleId, 'REF-RBAC-001');
    });

    test('Active company membership enforcement: inactive or missing CompanyMember is denied COMPANY permissions', async () => {
        const { evaluateSimulatedAccessLocal } = await import('../app/admin/referral/permissions.js');

        const inactiveRes = evaluateSimulatedAccessLocal({
            permissionCode: 'REFERRAL_CAMPAIGN_MANAGE',
            simulatedPlatformRole: 'USER',
            simulatedCompanyRole: 'COMPANY_ADMIN',
            companyId: 101,
            simulatedCompanyMemberActive: false
        });

        assert.equal(inactiveRes.allowed, false);
        assert.equal(inactiveRes.decisionCode, 'REF_ERR_TENANT_MISMATCH');
        assert.equal(inactiveRes.ruleId, 'REF-TENANT-001');

        const activeRes = evaluateSimulatedAccessLocal({
            permissionCode: 'REFERRAL_CAMPAIGN_MANAGE',
            simulatedPlatformRole: 'USER',
            simulatedCompanyRole: 'RECRUITER',
            companyId: 101,
            simulatedCompanyMemberActive: true
        });

        assert.equal(activeRes.allowed, true);
        assert.equal(activeRes.decisionCode, 'ACCESS_GRANTED_COMPANY_ROLE');
    });

    test('Least-privilege company roles: INTERVIEWER can evaluate stages but cannot transition stages or approve rewards', async () => {
        const { evaluateSimulatedAccessLocal } = await import('../app/admin/referral/permissions.js');

        const evalRes = evaluateSimulatedAccessLocal({
            permissionCode: 'REFERRAL_STAGE_EVALUATE',
            simulatedPlatformRole: 'USER',
            simulatedCompanyRole: 'INTERVIEWER',
            companyId: 101,
            simulatedCompanyMemberActive: true
        });
        assert.equal(evalRes.allowed, true);

        const transitionRes = evaluateSimulatedAccessLocal({
            permissionCode: 'REFERRAL_STAGE_TRANSITION',
            simulatedPlatformRole: 'USER',
            simulatedCompanyRole: 'INTERVIEWER',
            companyId: 101,
            simulatedCompanyMemberActive: true
        });
        assert.equal(transitionRes.allowed, false);

        const approveRes = evaluateSimulatedAccessLocal({
            permissionCode: 'REFERRAL_REWARD_APPROVE',
            simulatedPlatformRole: 'USER',
            simulatedCompanyRole: 'RECRUITER',
            companyId: 101,
            simulatedCompanyMemberActive: true
        });
        assert.equal(approveRes.allowed, false);
    });

    test('Personal resource ownership: users cannot access another user referral without company oversight', async () => {
        const { evaluateSimulatedAccessLocal } = await import('../app/admin/referral/permissions.js');

        const ownRes = evaluateSimulatedAccessLocal({
            permissionCode: 'REFERRAL_SUBMISSION_VIEW_OWN',
            simulatedPlatformRole: 'USER',
            resourceOwnerUserId: 1001
        });
        assert.equal(ownRes.allowed, true);

        const otherUserDenied = evaluateSimulatedAccessLocal({
            permissionCode: 'REFERRAL_SUBMISSION_VIEW_OWN',
            simulatedPlatformRole: 'USER',
            resourceOwnerUserId: 999999
        });
        assert.equal(otherUserDenied.allowed, false);
        assert.equal(otherUserDenied.ruleId, 'REF-RBAC-004');

        const oversightAllowed = evaluateSimulatedAccessLocal({
            permissionCode: 'REFERRAL_SUBMISSION_VIEW_OWN',
            simulatedPlatformRole: 'USER',
            simulatedCompanyRole: 'RECRUITER',
            companyId: 101,
            simulatedCompanyMemberActive: true,
            resourceOwnerUserId: 999999
        });
        assert.equal(oversightAllowed.allowed, true);
        assert.equal(oversightAllowed.decisionCode, 'ACCESS_GRANTED_COMPANY_OVERSIGHT');
    });

    test('Financial disbursement lock: REFERRAL_FINANCIAL_DISBURSE is denied by default even for SUPER_ADMIN', async () => {
        const { evaluateSimulatedAccessLocal } = await import('../app/admin/referral/permissions.js');

        const disburseRes = evaluateSimulatedAccessLocal({
            permissionCode: 'REFERRAL_FINANCIAL_DISBURSE',
            simulatedPlatformRole: 'SUPER_ADMIN',
            simulatedCompanyRole: 'COMPANY_OWNER',
            companyId: 101,
            simulatedCompanyMemberActive: true
        });

        assert.equal(disburseRes.allowed, false);
        assert.equal(disburseRes.decisionCode, 'REF_ERR_FINANCIAL_LOCK');
        assert.equal(disburseRes.ruleId, 'REF-AUTH-001');
    });

    test('referralPermissionGuard accurately evaluates effective permissions and denied overrides', async () => {
        const { referralPermissionGuard } = await import('../app/admin/referral/referral-client.js');

        const effectiveContext = {
            platformRole: 'USER',
            companyId: 101,
            companyRole: 'RECRUITER',
            companyMembershipActive: true,
            platformAdmin: false,
            effectivePermissions: ['REFERRAL_CAMPAIGN_MANAGE', 'REFERRAL_SUBMISSION_CREATE'],
            deniedPermissions: ['REFERRAL_FINANCIAL_DISBURSE']
        };

        assert.equal(referralPermissionGuard.hasEffectivePermission(effectiveContext, 'REFERRAL_CAMPAIGN_MANAGE'), true);
        assert.equal(referralPermissionGuard.hasEffectivePermission(effectiveContext, 'REFERRAL_SYSTEM_CONFIGURE'), false);
        assert.equal(referralPermissionGuard.hasEffectivePermission(effectiveContext, 'REFERRAL_FINANCIAL_DISBURSE'), false);
        assert.equal(referralPermissionGuard.isPlatformAdmin(effectiveContext), false);
        assert.equal(referralPermissionGuard.canManageCompanyReferrals(effectiveContext), true);
    });

    test('referralPermissionsApi exports expected client methods', async () => {
        const { referralPermissionsApi } = await import('../app/admin/referral/permissions.api.js');

        assert.equal(typeof referralPermissionsApi.getOverview, 'function');
        assert.equal(typeof referralPermissionsApi.getDefinitions, 'function');
        assert.equal(typeof referralPermissionsApi.getMatrix, 'function');
        assert.equal(typeof referralPermissionsApi.getEffectivePermissions, 'function');
        assert.equal(typeof referralPermissionsApi.evaluateAccess, 'function');
    });

    test('permissions.html semantic structure and 5-module cross-links are present', () => {
        const htmlPath = path.join(projectRoot, 'frontend', 'app', 'admin', 'referral', 'permissions.html');
        assert.ok(fs.existsSync(htmlPath), 'permissions.html must exist');

        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('Module 05'), 'Must display Module 05 badge');
        assert.ok(html.includes('id="tab-catalogue-btn"'), 'Must have catalogue tab');
        assert.ok(html.includes('id="tab-roles-btn"'), 'Must have roles tab');
        assert.ok(html.includes('id="tab-effective-btn"'), 'Must have effective permissions tab');
        assert.ok(html.includes('id="tab-evaluator-btn"'), 'Must have access evaluator tab');
        assert.ok(html.includes('id="permissions-table"'), 'Must have permissions table');

        // Verify 5-way navigation links across all 5 modules
        const refHtml = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'admin', 'referral', 'referral.html'), 'utf8');
        const domHtml = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'admin', 'referral', 'domain.html'), 'utf8');
        const schHtml = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'admin', 'referral', 'schema.html'), 'utf8');
        const apiHtml = fs.readFileSync(path.join(projectRoot, 'frontend', 'app', 'admin', 'referral', 'api.html'), 'utf8');

        assert.ok(refHtml.includes('permissions.html'), 'referral.html links to permissions.html');
        assert.ok(domHtml.includes('permissions.html'), 'domain.html links to permissions.html');
        assert.ok(schHtml.includes('permissions.html'), 'schema.html links to permissions.html');
        assert.ok(apiHtml.includes('permissions.html'), 'api.html links to permissions.html');
        assert.ok(html.includes('referral.html') && html.includes('domain.html') && html.includes('schema.html') && html.includes('api.html'));
    });
});

