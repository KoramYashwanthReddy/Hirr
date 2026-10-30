// ==================================================
// COMPANY OWNER SIDEBAR API
// Location: company-owner/layout/sidebar/sidebar.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

export const sidebarApi = {
    /**
     * Reads current user authentication & profile details from storage
     */
    getUserFromStorage() {
        try {
            const userStr = storage.getUser();
            if (userStr) {
                const user = typeof userStr === 'string' ? JSON.parse(userStr) : userStr;
                const name = user.fullName || user.name || 'Company Owner';
                const initials = name
                    .split(' ')
                    .map(part => part[0])
                    .join('')
                    .substring(0, 2)
                    .toUpperCase() || 'CO';
                return {
                    name,
                    initials,
                    email: user.email || '',
                    role: user.role || 'COMPANY_OWNER'
                };
            }
        } catch (e) {
            // fallback gracefully
        }
        return {
            name: 'Company Owner',
            initials: 'CO',
            email: '',
            role: 'COMPANY_OWNER'
        };
    },

    /**
     * Fetches current company membership details if needed for branding
     */
    async getCompanyContext() {
        try {
            const activeRes = await apiClient.request('/api/company/active-context', { method: 'GET' });
            if (activeRes && activeRes.data && activeRes.data.hasEligibleMemberships) {
                return activeRes;
            }
            return await apiClient.request('/api/company/my-memberships', { method: 'GET' });
        } catch (err) {
            return null;
        }
    },

    /**
     * Get active jobs count / stats for sidebar badge
     */
    async getJobStats(companyId) {
        try {
            if (!companyId) return null;
            return await apiClient.request(`/api/company/${companyId}/jobs/stats`, { method: 'GET' });
        } catch (err) {
            return null;
        }
    }
};
