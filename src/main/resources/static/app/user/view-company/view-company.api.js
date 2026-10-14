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
            const res = await apiClient.request(`/api/v1/network/follows/status/COMPANY/${companyId}`);
            return res && res.data ? res.data : res;
        } catch (err) {
            try {
                const fallback = await apiClient.request(`/api/follows/status?targetType=COMPANY&targetId=${companyId}`);
                return fallback && fallback.data ? fallback.data : fallback;
            } catch (fallbackErr) {
                console.warn('[ViewCompanyAPI] Failed to fetch follow status:', fallbackErr);
                return null;
            }
        }
    },

    async followCompany(companyId) {
        try {
            const res = await apiClient.request(`/api/v1/network/follows/COMPANY/${companyId}`, { method: 'POST' });
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('[ViewCompanyAPI] Retrying with legacy follow endpoint...', err);
            const res = await apiClient.request(`/api/companies/${companyId}/follow`, { method: 'POST' });
            return res && res.data ? res.data : res;
        }
    },

    async unfollowCompany(companyId) {
        try {
            const res = await apiClient.request(`/api/v1/network/follows/COMPANY/${companyId}`, { method: 'DELETE' });
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('[ViewCompanyAPI] Retrying with legacy unfollow endpoint...', err);
            const res = await apiClient.request(`/api/companies/${companyId}/unfollow`, { method: 'POST' });
            return res && res.data ? res.data : res;
        }
    }
};
