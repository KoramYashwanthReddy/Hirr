import test from 'node:test';
import assert from 'node:assert/strict';

import { IntegrationCoreApi } from '../../main/resources/static/app/integrations/core/api.js';
import {
    renderRolePermissionCard
} from '../../main/resources/static/app/integrations/ui/integration-components.js';

test('Role-Based Integration Permissions Frontend Tests (Module 12)', async (t) => {

    await t.test('IntegrationCoreApi exposes all Module 12 permission endpoints', () => {
        assert.equal(typeof IntegrationCoreApi.getPermissionDefinitions, 'function');
        assert.equal(typeof IntegrationCoreApi.getRoleIntegrationPermissions, 'function');
        assert.equal(typeof IntegrationCoreApi.updateRoleIntegrationPermissions, 'function');
    });

    await t.test('getPermissionDefinitions calls GET /api/v1/integrations/permissions/definitions', async () => {
        let calledUrl = '';
        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url) => {
            calledUrl = url;
            return {
                success: true,
                data: [
                    { name: 'INTEGRATION_CATALOG_READ', description: 'Read integration catalog', platformRestricted: false },
                    { name: 'INTEGRATION_PLATFORM_ADMIN', description: 'Full platform administration', platformRestricted: true }
                ]
            };
        };

        try {
            const result = await IntegrationCoreApi.getPermissionDefinitions();
            assert.equal(calledUrl, '/api/v1/integrations/permissions/definitions');
            assert.equal(result.data.length, 2);
            assert.equal(result.data[0].name, 'INTEGRATION_CATALOG_READ');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('getRoleIntegrationPermissions calls GET /api/v1/integrations/permissions/roles with companyId', async () => {
        let calledUrl = '';
        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url) => {
            calledUrl = url;
            return { success: true, data: [] };
        };

        try {
            await IntegrationCoreApi.getRoleIntegrationPermissions(101);
            assert.equal(calledUrl, '/api/v1/integrations/permissions/roles?companyId=101');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('updateRoleIntegrationPermissions sends PUT to /api/v1/integrations/permissions/roles', async () => {
        let calledUrl = '';
        let calledOptions = {};

        const originalRequest = IntegrationCoreApi.request;
        IntegrationCoreApi.request = async (url, options) => {
            calledUrl = url;
            calledOptions = options;
            return {
                success: true,
                data: {
                    role: 'RECRUITER',
                    permissions: ['INTEGRATION_INSTANCE_READ', 'INTEGRATION_CONNECT']
                }
            };
        };

        try {
            const payload = {
                role: 'RECRUITER',
                permissions: ['INTEGRATION_INSTANCE_READ', 'INTEGRATION_CONNECT'],
                reason: 'Enable recruiter ATS access'
            };
            const result = await IntegrationCoreApi.updateRoleIntegrationPermissions(101, payload);
            assert.equal(calledUrl, '/api/v1/integrations/permissions/roles?companyId=101');
            assert.equal(calledOptions.method, 'PUT');
            assert.deepEqual(JSON.parse(calledOptions.body), payload);
            assert.equal(result.data.role, 'RECRUITER');
        } finally {
            IntegrationCoreApi.request = originalRequest;
        }
    });

    await t.test('renderRolePermissionCard renders configurable role with action button', () => {
        const roleData = {
            role: 'RECRUITER',
            roleDisplayName: 'Recruiter',
            companyRole: true,
            platformRole: false,
            configurable: true,
            memberCount: 3,
            memberNames: ['Alice', 'Bob', 'Charlie'],
            permissions: ['INTEGRATION_INSTANCE_READ', 'INTEGRATION_CONNECT']
        };

        const html = renderRolePermissionCard(roleData);

        assert.match(html, /Recruiter/);
        assert.match(html, /data-role="RECRUITER"/);
        assert.match(html, /btn-edit-role-permissions/);
        assert.match(html, /INTEGRATION_INSTANCE_READ/);
        assert.match(html, /INTEGRATION_CONNECT/);
        assert.match(html, /3 Active Team Member\(s\)/);
    });

    await t.test('renderRolePermissionCard renders immutable role with Immutable badge and without configure button', () => {
        const roleData = {
            role: 'COMPANY_OWNER',
            roleDisplayName: 'Company Owner',
            companyRole: true,
            platformRole: false,
            configurable: false,
            memberCount: 1,
            memberNames: ['Chief Executive'],
            permissions: ['INTEGRATION_INSTANCE_READ', 'INTEGRATION_CREDENTIAL_MANAGE']
        };

        const html = renderRolePermissionCard(roleData);

        assert.match(html, /Company Owner/);
        assert.match(html, /IMMUTABLE ROOT/);
        assert.doesNotMatch(html, /btn-edit-role-permissions/);
    });
});
