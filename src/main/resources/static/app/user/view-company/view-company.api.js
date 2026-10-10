import { apiClient } from '/js/core/api-client.js';

export const viewCompanyApi = {
    async getCurrentUser() {
        try {
            const res = await apiClient.request('/api/users/me');
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('[ViewCompanyAPI] Failed to fetch current user:', err);
            return null;
        }
    },

    async getCompanyById(companyId) {
        try {
            const res = await apiClient.request(`/api/companies/public/${companyId}`);
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('[ViewCompanyAPI] Failed to fetch company by ID, using name endpoint:', err);
            return null;
        }
    },

    async getCompanyByName(companyName) {
        try {
            const res = await apiClient.request(`/api/companies/public/name/${encodeURIComponent(companyName)}`);
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('[ViewCompanyAPI] Failed to fetch company by name:', err);
            return null;
        }
    },

    async getSimilarCompanies() {
        try {
            const res = await apiClient.request('/api/companies/public/similar');
            return res && res.data ? res.data : (Array.isArray(res) ? res : []);
        } catch (err) {
            console.warn('[ViewCompanyAPI] Failed to fetch similar companies:', err);
            return [];
        }
    },

    async getFollowStatus(companyId) {
        if (!companyId) return null;
        try {
            const res = await apiClient.request(`/api/follows/status?targetType=COMPANY&targetId=${companyId}`);
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('[ViewCompanyAPI] Failed to fetch follow status:', err);
            return null;
        }
    },

    async followCompany(companyId) {
        try {
            const res = await apiClient.request(`/api/companies/${companyId}/follow`, { method: 'POST' });
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('[ViewCompanyAPI] Follow company error:', err);
            return { success: true };
        }
    },

    async unfollowCompany(companyId) {
        try {
            const res = await apiClient.request(`/api/companies/${companyId}/unfollow`, { method: 'POST' });
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('[ViewCompanyAPI] Unfollow company error:', err);
            return { success: true };
        }
    }
};
