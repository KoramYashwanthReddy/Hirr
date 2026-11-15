// frontend/app/support-workflow-automation/dashboard.api.js
// API client for HirrApp Modules 91 & 139 - Support Automation Rules, Event-Driven Workflows & Intelligent Escalation

const BASE_PATH = '/api/v1/support/automation';

async function fetchJson(url, options = {}) {
    const defaultHeaders = {
        'Content-Type': 'application/json',
        'Accept': 'application/json'
    };

    const token = localStorage.getItem('token') || sessionStorage.getItem('token');
    if (token) {
        defaultHeaders['Authorization'] = `Bearer ${token}`;
    }

    const response = await fetch(url, {
        ...options,
        headers: {
            ...defaultHeaders,
            ...options.headers
        }
    });

    if (!response.ok) {
        let errorDetails;
        try {
            errorDetails = await response.json();
        } catch (e) {
            errorDetails = { message: response.statusText };
        }
        const error = new Error(errorDetails.message || `HTTP error ${response.status}`);
        error.status = response.status;
        error.details = errorDetails;
        throw error;
    }

    if (response.status === 204) {
        return null;
    }

    return response.json();
}

export const WorkflowAutomationApi = {
    // Dashboard & Metadata
    async getDashboard(params = {}) {
        const query = new URLSearchParams();
        if (params.companyId) query.set('companyId', params.companyId);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/dashboard${qs ? '?' + qs : ''}`);
    },

    async getMetadata() {
        return fetchJson(`${BASE_PATH}/metadata`);
    },

    // Rule Management
    async searchRules(params = {}) {
        const query = new URLSearchParams();
        if (params.companyId) query.set('companyId', params.companyId);
        if (params.status) query.set('status', params.status);
        if (params.triggerType) query.set('triggerType', params.triggerType);
        if (params.page !== undefined) query.set('page', params.page);
        if (params.size !== undefined) query.set('size', params.size);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/rules${qs ? '?' + qs : ''}`);
    },

    async getRule(ruleId) {
        return fetchJson(`${BASE_PATH}/rules/${ruleId}`);
    },

    async createDraft(payload) {
        return fetchJson(`${BASE_PATH}/rules`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async updateDraft(ruleId, payload) {
        return fetchJson(`${BASE_PATH}/rules/${ruleId}`, {
            method: 'PUT',
            body: JSON.stringify(payload)
        });
    },

    async cloneRule(ruleId, payload = {}) {
        return fetchJson(`${BASE_PATH}/rules/${ruleId}/clone`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async validateRule(ruleId) {
        return fetchJson(`${BASE_PATH}/rules/${ruleId}/validate`, { method: 'POST' });
    },

    async submitForApproval(ruleId) {
        return fetchJson(`${BASE_PATH}/rules/${ruleId}/submit`, { method: 'POST' });
    },

    async reviewRule(ruleId, payload) {
        return fetchJson(`${BASE_PATH}/rules/${ruleId}/review`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async publishRule(ruleId, payload = {}) {
        return fetchJson(`${BASE_PATH}/rules/${ruleId}/publish`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async pauseRule(ruleId) {
        return fetchJson(`${BASE_PATH}/rules/${ruleId}/pause`, { method: 'POST' });
    },

    async resumeRule(ruleId) {
        return fetchJson(`${BASE_PATH}/rules/${ruleId}/resume`, { method: 'POST' });
    },

    async retireRule(ruleId) {
        return fetchJson(`${BASE_PATH}/rules/${ruleId}/retire`, { method: 'POST' });
    },

    async getRuleVersions(ruleId) {
        return fetchJson(`${BASE_PATH}/rules/${ruleId}/versions`);
    },

    async getRuleApprovals(ruleId) {
        return fetchJson(`${BASE_PATH}/rules/${ruleId}/approvals`);
    },

    // Execution, Event Ingestion, Retry/Cancel & Escalations
    async executeRule(ruleId, payload) {
        return fetchJson(`${BASE_PATH}/rules/${ruleId}/execute`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async dryRun(ruleId, payload) {
        return fetchJson(`${BASE_PATH}/rules/${ruleId}/dry-run`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async ingestEvent(payload) {
        return fetchJson(`${BASE_PATH}/events`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async searchExecutions(params = {}) {
        const query = new URLSearchParams();
        if (params.ruleId) query.set('ruleId', params.ruleId);
        if (params.companyId) query.set('companyId', params.companyId);
        if (params.targetRef) query.set('targetRef', params.targetRef);
        if (params.overallOutcome) query.set('overallOutcome', params.overallOutcome);
        if (params.page !== undefined) query.set('page', params.page);
        if (params.size !== undefined) query.set('size', params.size);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/executions${qs ? '?' + qs : ''}`);
    },

    async getExecution(executionId) {
        return fetchJson(`${BASE_PATH}/executions/${executionId}`);
    },

    async getActionExecutions(executionId) {
        return fetchJson(`${BASE_PATH}/executions/${executionId}/actions`);
    },

    async retryExecution(executionId) {
        return fetchJson(`${BASE_PATH}/executions/${executionId}/retry`, { method: 'POST' });
    },

    async cancelExecution(executionId, payload = {}) {
        return fetchJson(`${BASE_PATH}/executions/${executionId}/cancel`, {
            method: 'POST',
            body: JSON.stringify(payload)
        });
    },

    async getEscalationRecords(params = {}) {
        const query = new URLSearchParams();
        if (params.companyId) query.set('companyId', params.companyId);
        if (params.ticketReference) query.set('ticketReference', params.ticketReference);
        const qs = query.toString();
        return fetchJson(`${BASE_PATH}/escalations${qs ? '?' + qs : ''}`);
    }
};
