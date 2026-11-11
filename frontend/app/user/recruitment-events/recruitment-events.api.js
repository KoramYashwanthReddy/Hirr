/**
 * API client for Module 32 — Recruitment Event Integration & Reliable Event Processing
 */
const RecruitmentEventsApi = (() => {
    const ADMIN_URL = '/api/v1/admin/recruitment-events';

    async function request(url, options = {}) {
        let token = null;
        try {
            if (typeof localStorage !== 'undefined') {
                token = localStorage.getItem('token');
            } else if (typeof sessionStorage !== 'undefined') {
                token = sessionStorage.getItem('token');
            }
        } catch (_) {}

        const headers = {
            'Content-Type': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {}),
            ...options.headers
        };

        const response = await fetch(url, {
            ...options,
            headers
        });

        if (!response.ok) {
            let errorMsg = `HTTP ${response.status}: ${response.statusText}`;
            try {
                const errData = await response.json();
                errorMsg = errData.message || errorMsg;
            } catch (_) {}
            throw new Error(errorMsg);
        }

        const json = await response.json();
        return json.data;
    }

    return {
        getMetrics: () =>
            request(`${ADMIN_URL}/metrics`),

        getFailures: (resolved = null, page = 0, size = 20) => {
            const params = new URLSearchParams();
            if (resolved !== null && resolved !== undefined) {
                params.append('resolved', resolved);
            }
            params.append('page', page);
            params.append('size', size);
            return request(`${ADMIN_URL}/failures?${params.toString()}`);
        },

        getFailureById: (failureId) =>
            request(`${ADMIN_URL}/failures/${failureId}`),

        retryFailure: (failureId, retryRequest = {}) =>
            request(`${ADMIN_URL}/failures/${failureId}/retry`, {
                method: 'POST',
                body: JSON.stringify(retryRequest)
            }),

        dispatchPending: (batchSize = 50) =>
            request(`${ADMIN_URL}/dispatch-pending?batchSize=${batchSize}`, {
                method: 'POST'
            })
    };
})();

if (typeof module !== 'undefined' && module.exports) {
    module.exports = RecruitmentEventsApi;
}

export default RecruitmentEventsApi;

