/**
 * HYRR Super Admin - Feature Audit API Client
 * Location: static/app/superadmin/feature-audit/audit.api.js
 */
window.FeatureAuditAPI = (function() {
    const BASE_URL = '/api/super-admin/feature-audit';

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
            throw new Error('Session expired. Please log in again.');
        }

        const data = await res.json().catch(() => null);

        if (!res.ok) {
            let errorMsg = `Request failed (${res.status})`;
            if (data && data.message) {
                errorMsg = data.message;
            } else if (data && data.errors && typeof data.errors === 'object') {
                errorMsg = Object.values(data.errors).join(', ');
            }
            const error = new Error(errorMsg);
            error.status = res.status;
            error.data = data;
            throw error;
        }

        return data;
    }

    return {
        async fetchAuditLogs(params = {}) {
            const query = new URLSearchParams();
            if (params.page !== undefined) query.set('page', params.page);
            if (params.size !== undefined) query.set('size', params.size);
            if (params.search) query.set('search', params.search);
            if (params.category && params.category !== 'ALL') query.set('category', params.category);
            if (params.action && params.action !== 'ALL') query.set('action', params.action);
            if (params.outcome && params.outcome !== 'ALL') query.set('outcome', params.outcome);
            if (params.resourceType && params.resourceType !== 'ALL') query.set('resourceType', params.resourceType);
            if (params.featureKey && params.featureKey !== 'ALL') query.set('featureKey', params.featureKey);
            if (params.environmentKey && params.environmentKey !== 'ALL') query.set('environmentKey', params.environmentKey);
            if (params.actorEmail) query.set('actorEmail', params.actorEmail);
            if (params.correlationId) query.set('correlationId', params.correlationId);
            if (params.startDate) query.set('startDate', params.startDate);
            if (params.endDate) query.set('endDate', params.endDate);

            const res = await fetch(`${BASE_URL}?${query.toString()}`, {
                method: 'GET',
                headers: getHeaders()
            });
            return handleResponse(res);
        },

        async fetchAuditStats() {
            const res = await fetch(`${BASE_URL}/stats`, {
                method: 'GET',
                headers: getHeaders()
            });
            return handleResponse(res);
        },

        async fetchAuditDetail(idOrEventId) {
            const res = await fetch(`${BASE_URL}/${encodeURIComponent(idOrEventId)}`, {
                method: 'GET',
                headers: getHeaders()
            });
            return handleResponse(res);
        },

        async fetchSecurityEvents(params = {}) {
            const query = new URLSearchParams();
            if (params.page !== undefined) query.set('page', params.page);
            if (params.size !== undefined) query.set('size', params.size);
            if (params.search) query.set('search', params.search);
            if (params.startDate) query.set('startDate', params.startDate);
            if (params.endDate) query.set('endDate', params.endDate);

            const res = await fetch(`${BASE_URL}/security-events?${query.toString()}`, {
                method: 'GET',
                headers: getHeaders()
            });
            return handleResponse(res);
        },

        async verifyIntegrity(since = null) {
            const body = since ? JSON.stringify({ since: since }) : '{}';
            const res = await fetch(`${BASE_URL}/verify-integrity`, {
                method: 'POST',
                headers: getHeaders(),
                body: body
            });
            return handleResponse(res);
        },

        async exportCsv(params = {}) {
            const query = new URLSearchParams();
            if (params.search) query.set('search', params.search);
            if (params.category && params.category !== 'ALL') query.set('category', params.category);
            if (params.action && params.action !== 'ALL') query.set('action', params.action);
            if (params.outcome && params.outcome !== 'ALL') query.set('outcome', params.outcome);
            if (params.resourceType && params.resourceType !== 'ALL') query.set('resourceType', params.resourceType);
            if (params.featureKey && params.featureKey !== 'ALL') query.set('featureKey', params.featureKey);
            if (params.environmentKey && params.environmentKey !== 'ALL') query.set('environmentKey', params.environmentKey);
            if (params.startDate) query.set('startDate', params.startDate);
            if (params.endDate) query.set('endDate', params.endDate);
            if (params.limit) query.set('limit', params.limit);

            const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
            const headers = {};
            if (token) headers['Authorization'] = `Bearer ${token}`;

            const res = await fetch(`${BASE_URL}/export?${query.toString()}`, {
                method: 'GET',
                headers: headers
            });

            if (!res.ok) {
                throw new Error(`Export failed (${res.status})`);
            }

            const blob = await res.blob();
            const downloadUrl = window.URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.style.display = 'none';
            a.href = downloadUrl;
            a.download = `feature-audit-trail-${new Date().toISOString().slice(0, 10)}.csv`;
            document.body.appendChild(a);
            a.click();
            window.URL.revokeObjectURL(downloadUrl);
            document.body.removeChild(a);
        }
    };
})();
