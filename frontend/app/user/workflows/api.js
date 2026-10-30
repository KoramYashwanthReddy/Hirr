(() => {
    const token = () => localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');

    async function request(path, options = {}) {
        const headers = {'Content-Type': 'application/json', ...(options.headers || {})};
        const t = token();
        if (t) headers.Authorization = `Bearer ${t}`;
        const response = await fetch(`/api/v1/workflows${path}`, {...options, headers});
        const body = await response.json().catch(() => ({}));
        if (!response.ok) throw new Error(body.message || 'Workflow request failed');
        return body.data;
    }

    async function eventBusRequest(path, options = {}) {
        const headers = {'Content-Type': 'application/json', ...(options.headers || {})};
        const t = token();
        if (t) headers.Authorization = `Bearer ${t}`;
        const response = await fetch(`/api/v1/eventbus${path}`, {...options, headers});
        const body = await response.json().catch(() => ({}));
        if (!response.ok) throw new Error(body.message || 'Event bus request failed');
        return body.data;
    }

    window.WorkflowAPI = {
        catalog: () => request('/catalog'),
        list: () => request(''),
        create: value => request('', {method: 'POST', body: JSON.stringify(value)}),
        update: (id, value) => request(`/${id}`, {method: 'PUT', body: JSON.stringify(value)}),
        transition: (id, state) => request(`/${id}/${state}`, {method: 'POST'}),
        executions: id => request(`/${id}/executions`),
        retryExecution: (workflowId, executionId) => request(`/${workflowId}/executions/${executionId}/retry`, {method: 'POST'})
    };

    window.EventBusAPI = {
        catalog: () => eventBusRequest('/catalog'),
        history: (params) => {
            const q = new URLSearchParams(params || {}).toString();
            return eventBusRequest(`/history${q ? '?' + q : ''}`);
        },
        eventDetail: (eventId) => eventBusRequest(`/history/${eventId}`),
        triggerResults: (eventId) => eventBusRequest(`/history/${eventId}/triggers`),
        summary: () => eventBusRequest('/summary')
    };
})();
