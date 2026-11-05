/**
 * Workflow Automation & Emergency Controls API Client (Module 33)
 */
const WorkflowAutomationApi = {
    baseUrl: '/api/v1/workflows',

    getHeaders() {
        const token = localStorage.getItem('token') || localStorage.getItem('jwt_token') || sessionStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    },

    async getCatalog() {
        const response = await fetch(`${this.baseUrl}/catalog`, {
            method: 'GET',
            headers: this.getHeaders()
        });
        return response.json();
    },

    async listWorkflows() {
        const response = await fetch(this.baseUrl, {
            method: 'GET',
            headers: this.getHeaders()
        });
        return response.json();
    },

    async getWorkflow(id) {
        const response = await fetch(`${this.baseUrl}/${id}`, {
            method: 'GET',
            headers: this.getHeaders()
        });
        return response.json();
    },

    async createWorkflow(payload) {
        const response = await fetch(this.baseUrl, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify(payload)
        });
        return response.json();
    },

    async updateWorkflow(id, payload) {
        const response = await fetch(`${this.baseUrl}/${id}`, {
            method: 'PUT',
            headers: this.getHeaders(),
            body: JSON.stringify(payload)
        });
        return response.json();
    },

    async transitionLifecycle(id, targetStatus, notes = '') {
        const response = await fetch(`${this.baseUrl}/${id}/lifecycle`, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify({
                targetStatus: targetStatus,
                notes: notes
            })
        });
        return response.json();
    },

    async executeDryRun(payload) {
        const response = await fetch(`${this.baseUrl}/dry-run`, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify(payload)
        });
        return response.json();
    },

    async getEmergencyStatus() {
        const response = await fetch(`${this.baseUrl}/emergency/status`, {
            method: 'GET',
            headers: this.getHeaders()
        });
        return response.json();
    },

    async updateEmergencyControl(controlType, targetIdentifier, active, reason) {
        const response = await fetch(`${this.baseUrl}/emergency/control`, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify({
                controlType: controlType,
                targetIdentifier: targetIdentifier,
                active: active,
                reason: reason
            })
        });
        return response.json();
    },

    async getEmergencyAuditLogs() {
        const response = await fetch(`${this.baseUrl}/emergency/audit`, {
            method: 'GET',
            headers: this.getHeaders()
        });
        return response.json();
    }
};

