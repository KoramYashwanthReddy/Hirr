import { apiClient } from '/js/core/api-client.js';

export const adminRolesPermissionsApi = {
    async getRoles() {
        return await apiClient.request('/api/app/admin/roles', { method: 'GET' });
    },

    async getRoleById(roleId) {
        return await apiClient.request(`/api/app/admin/roles/${roleId}`, { method: 'GET' });
    },

    async createRole(roleData) {
        return await apiClient.request('/api/app/admin/roles', {
            method: 'POST',
            body: JSON.stringify(roleData)
        });
    },

    async updateRole(roleId, roleData) {
        return await apiClient.request(`/api/app/admin/roles/${roleId}`, {
            method: 'PUT',
            body: JSON.stringify(roleData)
        });
    },

    async deleteRole(roleId) {
        return await apiClient.request(`/api/app/admin/roles/${roleId}`, {
            method: 'DELETE'
        });
    },

    async getPermissions() {
        return await apiClient.request('/api/app/admin/permissions', { method: 'GET' });
    },

    async updateRolePermissions(roleId, permissions) {
        return await apiClient.request(`/api/app/admin/roles/${roleId}/permissions`, {
            method: 'PUT',
            body: JSON.stringify({ permissions })
        });
    }
};

if (typeof window !== 'undefined') {
    window.adminRolesPermissionsApi = adminRolesPermissionsApi;
}
