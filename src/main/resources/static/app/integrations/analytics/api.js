(() => {
    const token = () => localStorage.getItem('hyrr_access_token') ||
        localStorage.getItem('auth_token') ||
        localStorage.getItem('token') ||
        localStorage.getItem('careertrack_token');

    async function request(path, options = {}) {
        const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };
        const t = token();
        if (t) headers.Authorization = `Bearer ${t}`;

        const response = await fetch(`/api/v1/integrations/analytics${path}`, { ...options, headers });
        if (!response.ok) {
            const body = await response.json().catch(() => ({}));
            throw new Error(body.message || 'Request failed with status ' + response.status);
        }
        const body = await response.json().catch(() => ({}));
        return body.data;
    }

    async function downloadBlob(path, filename) {
        const headers = {};
        const t = token();
        if (t) headers.Authorization = `Bearer ${t}`;

        const response = await fetch(`/api/v1/integrations/analytics${path}`, { headers });
        if (!response.ok) {
            throw new Error('Export failed with status ' + response.status);
        }
        const blob = await response.blob();
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = filename || 'integration-analytics.csv';
        document.body.appendChild(a);
        a.click();
        window.URL.revokeObjectURL(url);
        document.body.removeChild(a);
    }

    window.IntegrationAnalyticsAPI = {
        getOverview: (from, to, interval = 'DAILY') => {
            let qs = `?interval=${interval}`;
            if (from) qs += `&from=${encodeURIComponent(from)}`;
            if (to) qs += `&to=${encodeURIComponent(to)}`;
            return request(`/overview${qs}`);
        },
        getTimeseries: (from, to, interval = 'DAILY') => {
            let qs = `?interval=${interval}`;
            if (from) qs += `&from=${encodeURIComponent(from)}`;
            if (to) qs += `&to=${encodeURIComponent(to)}`;
            return request(`/timeseries${qs}`);
        },
        getWebhooks: (from, to, endpointId = null) => {
            let qs = '?';
            if (from) qs += `from=${encodeURIComponent(from)}&`;
            if (to) qs += `to=${encodeURIComponent(to)}&`;
            if (endpointId) qs += `endpointId=${endpointId}&`;
            return request(`/webhooks${qs.endsWith('?') ? '' : qs.replace(/&$/, '')}`);
        },
        getWorkflows: (from, to, ruleId = null) => {
            let qs = '?';
            if (from) qs += `from=${encodeURIComponent(from)}&`;
            if (to) qs += `to=${encodeURIComponent(to)}&`;
            if (ruleId) qs += `ruleId=${ruleId}&`;
            return request(`/workflows${qs.endsWith('?') ? '' : qs.replace(/&$/, '')}`);
        },
        getEventBus: (from, to, eventType = null) => {
            let qs = '?';
            if (from) qs += `from=${encodeURIComponent(from)}&`;
            if (to) qs += `to=${encodeURIComponent(to)}&`;
            if (eventType) qs += `eventType=${encodeURIComponent(eventType)}&`;
            return request(`/eventbus${qs.endsWith('?') ? '' : qs.replace(/&$/, '')}`);
        },
        getProviders: (from, to) => {
            let qs = '?';
            if (from) qs += `from=${encodeURIComponent(from)}&`;
            if (to) qs += `to=${encodeURIComponent(to)}&`;
            return request(`/providers${qs.endsWith('?') ? '' : qs.replace(/&$/, '')}`);
        },
        exportCsv: (from, to) => {
            let qs = '?';
            if (from) qs += `from=${encodeURIComponent(from)}&`;
            if (to) qs += `to=${encodeURIComponent(to)}&`;
            const fname = `integration-analytics-${new Date().toISOString().slice(0, 10)}.csv`;
            return downloadBlob(`/export${qs.endsWith('?') ? '' : qs.replace(/&$/, '')}`, fname);
        }
    };
})();
