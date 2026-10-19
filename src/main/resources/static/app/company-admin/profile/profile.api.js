import { apiClient } from '/js/core/api-client.js';

export const profileApi = {
    async getCompanyId() {
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        if (userStr) {
            try {
                const u = JSON.parse(userStr);
                if (u.companyId || u.company_id) return u.companyId || u.company_id;
            } catch (e) {}
        }

        try {
            const res = await apiClient.request('/api/company/my-memberships', { method: 'GET' });
            if (res && res.data && Array.isArray(res.data) && res.data.length > 0) {
                return res.data[0].companyId || 1;
            }
        } catch (e) {
            console.warn('Failed to resolve companyId from memberships:', e);
        }

        return 1;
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
