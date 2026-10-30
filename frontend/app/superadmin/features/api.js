/**
 * HYRR Super Admin - Features API Layer
 * Feature: static/app/superadmin/features/
 */
window.FeaturesAPI = (function() {
    const BASE_URL = '/api/super-admin/features';

    function getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        };
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }
        return headers;
    }

    async function handleResponse(res) {
        if (res.status === 401) {
            localStorage.removeItem('hyrr_access_token');
            localStorage.removeItem('auth_token');
            localStorage.removeItem('token');
            window.location.replace('/auth/login/');
            throw new Error('Authentication expired. Please log in again.');
        }

        const data = await res.json().catch(() => null);

        if (!res.ok) {
            let errorMsg = `Request failed (${res.status})`;
            if (data) {
                if (data.message) {
                    errorMsg = data.message;
                } else if (data.errors && typeof data.errors === 'object') {
                    errorMsg = Object.values(data.errors).join(', ');
                }
            }
            const error = new Error(errorMsg);
            error.status = res.status;
            error.data = data;
            throw error;
        }

        return data;
    }

    return {
        async fetchFeatureFlags(params = {}) {
            const queryParams = new URLSearchParams();
            if (params.page !== undefined) queryParams.set('page', params.page);
            if (params.size !== undefined) queryParams.set('size', params.size);
            if (params.search) queryParams.set('search', params.search);
            if (params.category && params.category !== 'ALL') queryParams.set('category', params.category);
            if (params.status && params.status !== 'ALL') queryParams.set('status', params.status);
            if (params.owner) queryParams.set('owner', params.owner);
            if (params.sortBy) queryParams.set('sortBy', params.sortBy);
            if (params.sortDirection) queryParams.set('sortDirection', params.sortDirection);

            const url = `${BASE_URL}?${queryParams.toString()}`;
            const res = await fetch(url, { method: 'GET', headers: getHeaders() });
            const result = await handleResponse(res);
            return result.data;
        },

        async fetchStats() {
            const res = await fetch(`${BASE_URL}/stats`, { method: 'GET', headers: getHeaders() });
            const result = await handleResponse(res);
            return result.data;
        },

        async fetchFeatureFlag(id) {
            const res = await fetch(`${BASE_URL}/${id}`, { method: 'GET', headers: getHeaders() });
            const result = await handleResponse(res);
            return result.data;
        },

        async createFeatureFlag(flagData) {
            const res = await fetch(BASE_URL, {
                method: 'POST',
                headers: getHeaders(),
                body: JSON.stringify(flagData)
            });
            const result = await handleResponse(res);
            return result.data;
        },

        async updateFeatureFlag(id, flagData) {
            const res = await fetch(`${BASE_URL}/${id}`, {
                method: 'PUT',
                headers: getHeaders(),
                body: JSON.stringify(flagData)
            });
            const result = await handleResponse(res);
            return result.data;
        },

        async toggleFlag(id, status) {
            const res = await fetch(`${BASE_URL}/${id}/toggle`, {
                method: 'PUT',
                headers: getHeaders(),
                body: JSON.stringify({ status })
            });
            const result = await handleResponse(res);
            return result.data;
        },

        async updateStatus(id, enabled, reason = '') {
            const res = await fetch(`${BASE_URL}/${id}/status`, {
                method: 'PATCH',
                headers: getHeaders(),
                body: JSON.stringify({ enabled, reason })
            });
            const result = await handleResponse(res);
            return result.data;
        },

        async archiveFlag(id, reason = '') {
            const res = await fetch(`${BASE_URL}/${id}/archive`, {
                method: 'POST',
                headers: getHeaders(),
                body: JSON.stringify({ reason })
            });
            const result = await handleResponse(res);
            return result.data;
        },

        async fetchHistory(id) {
            const res = await fetch(`${BASE_URL}/${id}/history`, { method: 'GET', headers: getHeaders() });
            const result = await handleResponse(res);
            return result.data;
        }
    };
})();
