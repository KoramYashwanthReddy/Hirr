(() => {
    const token = () => localStorage.getItem('hyrr_access_token') ||
        localStorage.getItem('auth_token') ||
        localStorage.getItem('token') ||
        localStorage.getItem('careertrack_token');

    async function request(path, options = {}) {
        const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };
        const t = token();
        if (t) headers.Authorization = `Bearer ${t}`;

        const response = await fetch(`/api/v1/integrations/health${path}`, { ...options, headers });
        const body = await response.json().catch(() => ({}));
        if (!response.ok) {
            throw new Error(body.message || 'Request failed with status ' + response.status);
        }
        return body.data;
    }

    window.IntegrationHealthAPI = {
        getSummary: (windowMinutes = 1440) => request(`/summary?windowMinutes=${windowMinutes}`),
        getInstance: (id, windowMinutes = 1440) => request(`/instances/${id}?windowMinutes=${windowMinutes}`),
        checkInstance: (id) => request(`/instances/${id}/check`, { method: 'POST' }),
        getWebhook: (id, windowMinutes = 1440) => request(`/webhooks/${id}?windowMinutes=${windowMinutes}`),
        getWorkflows: (windowMinutes = 1440) => request(`/workflows?windowMinutes=${windowMinutes}`),
        getEventBus: (windowMinutes = 1440) => request(`/eventbus?windowMinutes=${windowMinutes}`),
        getAlerts: () => request('/alerts'),
        acknowledgeAlert: (alertId, note = '') => request(`/alerts/${alertId}/ack`, {
            method: 'POST',
            body: JSON.stringify({ note })
        })
    };
})();
