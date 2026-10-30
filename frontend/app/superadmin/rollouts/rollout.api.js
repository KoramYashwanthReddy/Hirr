/**
 * Super Admin Rollout Management API Client
 */
const RolloutAPI = (function() {
    function getAuthHeaders() {
        const token = localStorage.getItem('hyrr_access_token') ||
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
        async getStats() {
            const res = await fetch('/api/super-admin/rollouts/stats', {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getRollouts({ page = 0, size = 10, status = '', rolloutUnit = '', search = '' } = {}) {
            const params = new URLSearchParams({
                page: page.toString(),
                size: size.toString()
            });
            if (status) params.append('status', status);
            if (rolloutUnit) params.append('rolloutUnit', rolloutUnit);
            if (search) params.append('search', search);

            const res = await fetch(`/api/super-admin/rollouts?${params.toString()}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getRolloutById(id) {
            const res = await fetch(`/api/super-admin/rollouts/${id}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async createRollout(payload) {
            const res = await fetch('/api/super-admin/rollouts', {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            return handleResponse(res);
        },

        async updateRollout(id, payload) {
            const res = await fetch(`/api/super-admin/rollouts/${id}`, {
                method: 'PUT',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            return handleResponse(res);
        },

        async activateRollout(id) {
            const res = await fetch(`/api/super-admin/rollouts/${id}/activate`, {
                method: 'POST',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async pauseRollout(id) {
            const res = await fetch(`/api/super-admin/rollouts/${id}/pause`, {
                method: 'POST',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async resumeRollout(id) {
            const res = await fetch(`/api/super-admin/rollouts/${id}/resume`, {
                method: 'POST',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async stopRollout(id) {
            const res = await fetch(`/api/super-admin/rollouts/${id}/stop`, {
                method: 'POST',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async archiveRollout(id) {
            const res = await fetch(`/api/super-admin/rollouts/${id}/archive`, {
                method: 'POST',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async previewRollout(id, subjectId, rolloutUnit) {
            const res = await fetch(`/api/super-admin/rollouts/${id}/preview`, {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify({ subjectId, rolloutUnit })
            });
            return handleResponse(res);
        },

        async getFeatureFlags() {
            const res = await fetch('/api/super-admin/features?page=0&size=100', {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getEnvironments() {
            const res = await fetch('/api/super-admin/environments?page=0&size=100', {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        }
    };
})();
