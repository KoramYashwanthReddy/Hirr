import { apiClient } from '/js/core/api-client.js';

export const viewCompanyApi = {
    async getCurrentUser() {
        try {
            const res = await apiClient.request('/api/users/me');
            return res && res.data ? res.data : res;
        } catch (err) {
            return null;
        }
    },

    async getCompanyById(companyId) {
        if (!companyId) return null;
        try {
            const res = await apiClient.request(`/api/companies/public/${companyId}`);
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('[ViewCompanyAPI] Failed to fetch company by ID:', err);
            return null;
        }
    },

    async getCompanyByName(companyName) {
        if (!companyName) return null;
        try {
            const res = await apiClient.request(`/api/companies/public/name/${encodeURIComponent(companyName)}`);
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('[ViewCompanyAPI] Failed to fetch company by name:', err);
            return null;
        }
    },

    async getCompanyByDomain(domain) {
        if (!domain) return null;
        try {
            const res = await apiClient.request(`/api/companies/public/domain/${encodeURIComponent(domain)}`);
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('[ViewCompanyAPI] Failed to fetch company by domain:', err);
            return null;
        }
    },

    async getCompanyJobs(companyId, params = {}) {
        if (!companyId) return { content: [], totalElements: 0 };
        try {
            const queryParams = new URLSearchParams();
            if (params.query) queryParams.set('query', params.query);
            if (params.department && params.department !== 'all') queryParams.set('department', params.department);
            if (params.location && params.location !== 'all') queryParams.set('location', params.location);
            if (params.employmentType && params.employmentType !== 'all') queryParams.set('employmentType', params.employmentType);
            if (params.page !== undefined) queryParams.set('page', params.page);
            if (params.size !== undefined) queryParams.set('size', params.size);

            const queryString = queryParams.toString() ? `?${queryParams.toString()}` : '';
            const res = await apiClient.request(`/api/companies/public/${companyId}/jobs${queryString}`);
            return res && res.data ? res.data : (res || { content: [], totalElements: 0 });
        } catch (err) {
            console.warn('[ViewCompanyAPI] Failed to fetch company jobs:', err);
            return { content: [], totalElements: 0 };
        }
    },

    async getCareersPageData(companyId) {
        if (!companyId) return null;
        try {
            const res = await apiClient.request(`/api/companies/public/${companyId}/careers`);
            return res && res.data ? res.data : res;
        } catch (err) {
            console.warn('[ViewCompanyAPI] Failed to fetch careers page data:', err);
            return null;
        }
    },

    async getCompanyMedia(companyId) {
        if (!companyId) return [];
        try {
            const res = await apiClient.request(`/api/companies/public/${companyId}/media`);
            return res && res.data ? res.data : (Array.isArray(res) ? res : []);
        } catch (err) {
            console.warn('[ViewCompanyAPI] Failed to fetch public company media:', err);
            return [];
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
                return null;
            }
        }
    },

    async followCompany(companyId) {
        try {
            const res = await apiClient.request(`/api/v1/network/follows/COMPANY/${companyId}`, { method: 'POST' });
            return res && res.data ? res.data : res;
        } catch (err) {
            const res = await apiClient.request(`/api/companies/${companyId}/follow`, { method: 'POST' });
            return res && res.data ? res.data : res;
        }
    },

    async unfollowCompany(companyId) {
        try {
            const res = await apiClient.request(`/api/v1/network/follows/COMPANY/${companyId}`, { method: 'DELETE' });
            return res && res.data ? res.data : res;
        } catch (err) {
            const res = await apiClient.request(`/api/companies/${companyId}/unfollow`, { method: 'POST' });
            return res && res.data ? res.data : res;
        }
    }
};
