/**
 * Super Admin Feature Flag Company Overrides API Client
 */
const CompanyOverrideAPI = (function() {
    function getAuthHeaders() {
        const token = localStorage.getItem('hyrr_access_token') ||
                      localStorage.getItem('hyrrapp_access_token') ||
                      localStorage.getItem('auth_token') ||
                      localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    async function handleResponse(response) {
        if (response.status === 401) {
            window.location.replace('/auth/login/');
            throw new Error('Unauthorized');
        }
        const json = await response.json().catch(() => null);
        if (!response.ok) {
            const message = (json && json.message) || (json && json.error) || `HTTP error ${response.status}`;
            throw new Error(message);
        }
        return json && json.data !== undefined ? json.data : json;
    }

    return {
        async getSummary() {
            const res = await fetch('/api/super-admin/company-overrides/summary', {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getOverrides({
            companyId = '',
            featureFlagId = '',
            environmentId = '',
            status = '',
            overrideType = '',
            search = '',
            page = 0,
            size = 10,
            sortBy = 'createdAt',
            sortDirection = 'DESC'
        } = {}) {
            const params = new URLSearchParams({
                page: page.toString(),
                size: size.toString(),
                sortBy,
                sortDirection
            });
            if (companyId) params.append('companyId', companyId);
            if (featureFlagId) params.append('featureFlagId', featureFlagId);
            if (environmentId) params.append('environmentId', environmentId);
            if (status && status !== 'ALL') params.append('status', status);
            if (overrideType && overrideType !== 'ALL') params.append('overrideType', overrideType);
            if (search) params.append('search', search);

            const res = await fetch(`/api/super-admin/company-overrides?${params.toString()}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getOverrideById(overrideId) {
            const res = await fetch(`/api/super-admin/company-overrides/${overrideId}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async createOverride(payload) {
            const res = await fetch('/api/super-admin/company-overrides', {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            return handleResponse(res);
        },

        async updateOverride(overrideId, payload) {
            const res = await fetch(`/api/super-admin/company-overrides/${overrideId}`, {
                method: 'PUT',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            return handleResponse(res);
        },

        async revokeOverride(overrideId) {
            const res = await fetch(`/api/super-admin/company-overrides/${overrideId}/revoke`, {
                method: 'POST',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getHistory(overrideId) {
            const res = await fetch(`/api/super-admin/company-overrides/${overrideId}/history`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getEffectiveFeature(companyId, featureKey) {
            const res = await fetch(`/api/super-admin/company-overrides/companies/${companyId}/features/${encodeURIComponent(featureKey)}/effective`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getCompanies() {
            const res = await fetch('/api/super-admin/companies?size=100', {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getFeatureFlags() {
            const res = await fetch('/api/super-admin/feature-flags?size=100', {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getEnvironments() {
            const res = await fetch('/api/super-admin/environments', {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        }
    };
})();
