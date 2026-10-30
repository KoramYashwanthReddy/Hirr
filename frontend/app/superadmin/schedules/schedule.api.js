/**
 * Super Admin Feature Flag Scheduling API Client
 */
const ScheduleAPI = (function() {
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
            const res = await fetch('/api/super-admin/feature-schedules/summary', {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getSchedules({
            featureFlagId = '',
            environmentId = '',
            status = '',
            operationType = '',
            search = '',
            page = 0,
            size = 10,
            sortBy = 'scheduledTime',
            sortDirection = 'ASC'
        } = {}) {
            const params = new URLSearchParams({
                page: page.toString(),
                size: size.toString(),
                sortBy,
                sortDirection
            });
            if (featureFlagId) params.append('featureFlagId', featureFlagId);
            if (environmentId) params.append('environmentId', environmentId);
            if (status && status !== 'ALL') params.append('status', status);
            if (operationType && operationType !== 'ALL') params.append('operationType', operationType);
            if (search) params.append('search', search);

            const res = await fetch(`/api/super-admin/feature-schedules?${params.toString()}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getScheduleById(id) {
            const res = await fetch(`/api/super-admin/feature-schedules/${id}`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async createSchedule(payload) {
            const res = await fetch('/api/super-admin/feature-schedules', {
                method: 'POST',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            return handleResponse(res);
        },

        async updateSchedule(id, payload) {
            const res = await fetch(`/api/super-admin/feature-schedules/${id}`, {
                method: 'PUT',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });
            return handleResponse(res);
        },

        async cancelSchedule(id) {
            const res = await fetch(`/api/super-admin/feature-schedules/${id}/cancel`, {
                method: 'POST',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async retrySchedule(id) {
            const res = await fetch(`/api/super-admin/feature-schedules/${id}/retry`, {
                method: 'POST',
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getScheduleHistory(id) {
            const res = await fetch(`/api/super-admin/feature-schedules/${id}/history`, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getFeatures() {
            const res = await fetch('/api/super-admin/features?size=100', {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getEnvironments() {
            const res = await fetch('/api/super-admin/environments?size=100', {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        },

        async getRollouts(featureFlagId = '', environmentId = '') {
            let url = '/api/super-admin/rollouts?size=100';
            if (featureFlagId) url += `&featureFlagId=${featureFlagId}`;
            if (environmentId) url += `&environmentId=${environmentId}`;
            const res = await fetch(url, {
                headers: getAuthHeaders()
            });
            return handleResponse(res);
        }
    };
})();
