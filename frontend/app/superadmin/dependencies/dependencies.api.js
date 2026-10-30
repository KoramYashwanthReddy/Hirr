/**
 * Super Admin Feature Flag Dependencies API Client
 */
const DependencyAPI = (function() {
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
            const res = await fetch('/api/super-admin/feature-dependencies/summary', {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getDependencies({
            dependentFlagId = '',
            requiredFlagId = '',
            status = '',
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
            if (dependentFlagId) params.append('dependentFlagId', dependentFlagId);
            if (requiredFlagId) params.append('requiredFlagId', requiredFlagId);
            if (status && status !== 'ALL') params.append('status', status);
            if (search) params.append('search', search);

            const res = await fetch(`/api/super-admin/feature-dependencies?${params.toString()}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getDependencyById(dependencyId) {
            const res = await fetch(`/api/super-admin/feature-dependencies/${dependencyId}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async createDependency(payload) {
            const res = await fetch('/api/super-admin/feature-dependencies', {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            return handleResponse(res);
        },

        async updateDependency(dependencyId, payload) {
            const res = await fetch(`/api/super-admin/feature-dependencies/${dependencyId}`, {
                method: 'PUT',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            return handleResponse(res);
        },

        async deactivateDependency(dependencyId) {
            const res = await fetch(`/api/super-admin/feature-dependencies/${dependencyId}?permanent=false`, {
                method: 'DELETE',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async deleteDependency(dependencyId) {
            const res = await fetch(`/api/super-admin/feature-dependencies/${dependencyId}?permanent=true`, {
                method: 'DELETE',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async validateDependency(dependentFlagId, requiredFlagId) {
            const res = await fetch('/api/super-admin/feature-dependencies/validate', {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify({ dependentFlagId, requiredFlagId })
            });
            return handleResponse(res);
        },

        async getDependenciesForFeature(featureId) {
            const res = await fetch(`/api/super-admin/feature-dependencies/features/${featureId}/dependencies`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getDependentsForFeature(featureId) {
            const res = await fetch(`/api/super-admin/feature-dependencies/features/${featureId}/dependents`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async previewDependencyEvaluation(featureId) {
            const res = await fetch(`/api/super-admin/feature-dependencies/features/${featureId}/preview`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getHistory(dependencyId) {
            const res = await fetch(`/api/super-admin/feature-dependencies/${dependencyId}/history`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getFeatureFlags() {
            const res = await fetch('/api/super-admin/feature-flags?size=100', {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        }
    };
})();
