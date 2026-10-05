// ==================================================
// COMPANY OWNER RECRUITMENT - APPLICATIONS API
// Location: company-owner/recruitment/applications/applications.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const applicationsApi = {
    /**
     * Get user memberships to determine company context
     */
    async getMyMemberships() {
        try {
            return await apiClient.request('/api/company/my-memberships', { method: 'GET' });
        } catch (error) {
            return null;
        }
    },

    /**
     * Get applications list with status & company filter
     */
    async getApplications(params = {}) {
        const query = new URLSearchParams();
        let companyId = params.companyId;

        if (!companyId) {
            const memRes = await this.getMyMemberships();
            if (memRes && memRes.data && memRes.data.length > 0 && memRes.data[0].company) {
                companyId = memRes.data[0].company.id;
            }
        }

        if (!companyId) {
            const user = this.getCurrentUser();
            companyId = user ? (user.companyId || user.company_id) : null;
        }

        if (companyId) query.append('companyId', companyId);
        if (params.status) query.append('status', params.status);
        if (params.page !== undefined) query.append('page', params.page);
        query.append('size', params.size || 50);
        const qs = query.toString();
        try {
            return await apiClient.request(`/api/recruiter/applications${qs ? '?' + qs : ''}`, { method: 'GET' });
        } catch (error) {
            return { success: false, data: [] };
        }
    },

    /**
     * Get application pipeline statistics
     */
    async getApplicationStats(companyId) {
        try {
            const url = `/api/recruiter/pipeline${companyId ? '?companyId=' + companyId : ''}`;
            return await apiClient.request(url, { method: 'GET' });
        } catch (error) {
            return null;
        }
    },

    /**
     * Update application candidate stage
     */
    async updateStatus(applicationId, newStatus) {
        return await apiClient.request(`/api/recruiter/applications/${applicationId}/status?status=${encodeURIComponent(newStatus)}`, {
            method: 'PUT'
        });
    },

    /**
     * Get logged in user context
     */
    getCurrentUser() {
        try {
            const raw = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
            return raw ? JSON.parse(raw) : null;
        } catch (e) {
            return null;
        }
    }
};

