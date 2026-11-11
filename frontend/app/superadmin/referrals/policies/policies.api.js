/**
 * Global Referral Policy & Reward Governance - API Client
 * Hirr Super Admin Console
 */
const PolicyApi = (function () {
    const API_BASE = '/api/v1/superadmin/referrals/policies';

    function getAuthToken() {
        return localStorage.getItem('hyrr_access_token') ||
            localStorage.getItem('auth_token') ||
            localStorage.getItem('token') ||
            localStorage.getItem('hyrr_token');
    }

    async function request(url, options = {}) {
        const token = getAuthToken();
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {}),
            ...(options.headers || {})
        };

        const config = {
            ...options,
            headers
        };

        try {
            const response = await fetch(url, config);
            if (response.status === 401 || response.status === 403) {
                console.error('Unauthorized request to Super Admin Policy API');
                if (response.status === 401) {
                    window.location.replace('/auth/login/');
                }
            }
            const data = await response.json();
            return data;
        } catch (error) {
            console.error(`API Error on [${options.method || 'GET'} ${url}]:`, error);
            throw error;
        }
    }

    return {
        /**
         * Fetch KPI policy counts across statuses and categories
         */
        async getMetrics() {
            return request(`${API_BASE}/metrics`);
        },

        /**
         * Search global referral policies with filters and pagination
         */
        async searchPolicies({ category, status, q, page = 0, size = 15 } = {}) {
            const params = new URLSearchParams();
            if (category && category !== 'ALL') params.append('category', category);
            if (status && status !== 'ALL') params.append('status', status);
            if (q && q.trim()) {
                params.append('query', q.trim());
                params.append('q', q.trim());
            }
            params.append('page', page);
            params.append('size', size);

            return request(`${API_BASE}?${params.toString()}`);
        },

        /**
         * Get full policy detail including all versions, active version, draft version, and audit log
         */
        async getPolicyDetail(policyKey) {
            return request(`${API_BASE}/${encodeURIComponent(policyKey)}`);
        },

        /**
         * Create a brand-new policy draft
         */
        async createPolicy(policyData) {
            return request(API_BASE, {
                method: 'POST',
                body: JSON.stringify(policyData)
            });
        },

        /**
         * Update current policy draft
         */
        async updatePolicyDraft(policyKey, updateData) {
            return request(`${API_BASE}/${encodeURIComponent(policyKey)}/draft`, {
                method: 'PUT',
                body: JSON.stringify(updateData)
            });
        },

        /**
         * Validate current draft against all platform constraints and business invariants
         */
        async validateDraft(policyKey) {
            return request(`${API_BASE}/${encodeURIComponent(policyKey)}/validate`, {
                method: 'POST'
            });
        },

        /**
         * Retrieve side-by-side diff between draft and active published version
         */
        async getDiff(policyKey) {
            return request(`${API_BASE}/${encodeURIComponent(policyKey)}/diff`);
        },

        /**
         * Publish draft version to platform (immediate or scheduled)
         */
        async publishPolicy(policyKey, publishData) {
            return request(`${API_BASE}/${encodeURIComponent(policyKey)}/publish`, {
                method: 'POST',
                body: JSON.stringify(publishData)
            });
        },

        /**
         * Retire active policy version
         */
        async retirePolicy(policyKey, reason) {
            const params = new URLSearchParams();
            if (reason) params.append('reason', reason);
            return request(`${API_BASE}/${encodeURIComponent(policyKey)}/retire?${params.toString()}`, {
                method: 'POST'
            });
        }
    };
})();

window.PolicyApi = PolicyApi;

