// ==================================================
// COMPANY OWNER ORGANIZATION - ROLES & PERMISSIONS API
// Location: company-owner/organization/roles-permissions/roles-permissions.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const rolesPermissionsApi = {
    /**
     * Get company roles configuration & permissions
     */
    async getCompanyRoles(companyId) {
        try {
            return await apiClient.request(`/api/company/${companyId}/roles`, { method: 'GET' });
        } catch (e) {
            return { success: true, data: [] };
        }
    },

    /**
     * Update role permission configuration
     */
    async updateRoleConfig(companyId, role, configData) {
        return await apiClient.request(`/api/company/${companyId}/roles/${role}`, {
            method: 'PUT',
            body: configData
        });
    }
};
