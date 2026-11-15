/**
 * Real API client for HirrApp Distributed Tracing & Centralized Logging (Module 106).
 */
const ObservabilityApi = (() => {
    const BASE_URL = '/api/v1/support/observability';

    function getHeaders() {
        const token = localStorage.getItem('token') || sessionStorage.getItem('token');
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        };
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }
        return headers;
    }

    async function request(endpoint, options = {}) {
        const url = `${BASE_URL}${endpoint}`;
        const config = {
            ...options,
            headers: {
                ...getHeaders(),
                ...(options.headers || {})
            }
        };

        const res = await fetch(url, config);
        const data = await res.json().catch(() => ({}));
        if (!res.ok) {
            throw new Error(data.message || `HTTP ${res.status}: ${res.statusText}`);
        }
        return data.data;
    }

    return {
        getCatalog: () => request('/catalog'),
        getHealth: () => request('/health'),
        getConfig: () => request('/config'),
        updateLogLevel: (payload) => request('/config/log-level', {
            method: 'POST',
            body: JSON.stringify(payload)
        }),
        getTraces: (params = {}) => {
            const qs = new URLSearchParams();
            if (params.traceId) qs.set('traceId', params.traceId);
            if (params.name) qs.set('name', params.name);
            if (params.status) qs.set('status', params.status);
            if (params.minDurationMs) qs.set('minDurationMs', params.minDurationMs);
            if (params.limit) qs.set('limit', params.limit);
            const queryStr = qs.toString() ? `?${qs.toString()}` : '';
            return request(`/traces${queryStr}`);
        },
        getTraceDetail: (traceId) => request(`/traces/${encodeURIComponent(traceId)}`),
        simulateTrace: (payload) => request('/traces/simulate', {
            method: 'POST',
            body: JSON.stringify(payload)
        }),
        testRedaction: (text) => request('/redaction/test', {
            method: 'POST',
            body: JSON.stringify({ text })
        })
    };
})();

if (typeof module !== 'undefined' && module.exports) {
    module.exports = ObservabilityApi;
}

