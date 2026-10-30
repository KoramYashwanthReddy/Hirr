// ==================================================
// COMPANY OWNER ORGANIZATION - DEPARTMENTS API
// Location: company-owner/organization/departments/departments.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const departmentsApi = {
    /**
     * Get company departments list from DB
     */
    async getDepartments(status) {
        try {
            const query = status ? `?status=${encodeURIComponent(status)}` : '';
            return await apiClient.request(`/api/company/departments${query}`, { method: 'GET' });
        } catch (e) {
            console.error('Error fetching departments:', e);
            return { success: false, data: [] };
        }
    },

    /**
     * Get company departments summary statistics from DB
     */
    async getDepartmentSummary() {
        try {
            return await apiClient.request('/api/company/departments/summary', { method: 'GET' });
        } catch (e) {
            console.error('Error fetching department summary:', e);
            return { success: false, data: null };
        }
    },

    /**
     * Create department in DB
     */
    async createDepartment(deptData) {
        return await apiClient.request('/api/company/departments', {
            method: 'POST',
            body: deptData
        });
    },

    /**
     * Update department in DB
     */
    async updateDepartment(id, deptData) {
        return await apiClient.request(`/api/company/departments/${id}`, {
            method: 'PUT',
            body: deptData
        });
    },

    /**
     * Delete/Archive department in DB
     */
    async deleteDepartment(id) {
        return await apiClient.request(`/api/company/departments/${id}`, {
            method: 'DELETE'
        });
    }
};
