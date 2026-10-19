import { apiClient } from '/js/core/api-client.js';

export const profileApi = {
    async getCompanyId() {
        try {
            const contextRes = await apiClient.request('/api/company/active-context', { method: 'GET' });
            if (contextRes && contextRes.data && contextRes.data.hasEligibleMemberships && contextRes.data.companyId) {
                return contextRes.data.companyId;
            }
        } catch (e) {
            console.warn('Failed to resolve active company context:', e);
        }

        try {
            const res = await apiClient.request('/api/company/my-memberships', { method: 'GET' });
            if (res && res.data && Array.isArray(res.data) && res.data.length > 0) {
                const current = res.data.find(m => m.isCurrentContext) || res.data.find(m => m.isEligibleForWorkspace) || res.data[0];
                if (current && current.companyId) return current.companyId;
            }
        } catch (e) {
            console.warn('Failed to resolve companyId from memberships:', e);
        }

        const stored = localStorage.getItem('current_company_id') || localStorage.getItem('active_company_id') || localStorage.getItem('company_id');
        return stored ? parseInt(stored, 10) : null;
    },

    async getProfile() {
        const companyId = await this.getCompanyId();
        try {
            const res = await apiClient.request(`/api/company/${companyId}/canonical-profile`);
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('Failed to fetch canonical profile:', err);
            return null;
        }
    },

    async saveProfile(data) {
        const companyId = await this.getCompanyId();
        return await apiClient.request(`/api/company/${companyId}/canonical-profile`, {
            method: 'PUT',
            body: data
        });
    }
};
