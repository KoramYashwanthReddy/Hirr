/**
 * Super Admin Verification Workflow API Client
 * Path: src/main/resources/static/app/superadmin/verification-workflow/api.js
 */
const WorkflowConfigApi = {
    getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        };
    },

    async handleResponse(res) {
        if (!res.ok) {
            let errorMsg = `Server error (${res.status})`;
            try {
                const errJson = await res.json();
                errorMsg = errJson.message || errJson.error || errorMsg;
            } catch (e) {
                const text = await res.text();
                if (text) errorMsg = text;
            }
            throw new Error(errorMsg);
        }
        const json = await res.json();
        return json.data !== undefined ? json.data : json;
    },

    async getAllWorkflows() {
        const res = await fetch('/api/admin/verification-workflows', {
            method: 'GET',
            headers: this.getHeaders()
        });
        return this.handleResponse(res);
    },

    async getWorkflowById(id, version) {
        const url = version ? `/api/admin/verification-workflows/${id}?version=${version}` : `/api/admin/verification-workflows/${id}`;
        const res = await fetch(url, {
            method: 'GET',
            headers: this.getHeaders()
        });
        return this.handleResponse(res);
    },

    async getActiveWorkflow() {
        const res = await fetch('/api/admin/verification-workflows/active', {
            method: 'GET',
            headers: this.getHeaders()
        });
        return this.handleResponse(res);
    },

    async createWorkflowDraft(payload) {
        const res = await fetch('/api/admin/verification-workflows', {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify(payload)
        });
        return this.handleResponse(res);
    },

    async createNewVersionDraft(id, changeSummary) {
        const res = await fetch(`/api/admin/verification-workflows/${id}/versions`, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify({ changeSummary })
        });
        return this.handleResponse(res);
    },

    async updateVersionStages(versionId, stages) {
        const res = await fetch(`/api/admin/verification-workflows/versions/${versionId}/stages`, {
            method: 'PUT',
            headers: this.getHeaders(),
            body: JSON.stringify(stages)
        });
        return this.handleResponse(res);
    },

    async validateWorkflow(versionId) {
        const res = await fetch(`/api/admin/verification-workflows/versions/${versionId}/validate`, {
            method: 'POST',
            headers: this.getHeaders()
        });
        return this.handleResponse(res);
    },

    async validateStageDefinitions(stages) {
        const res = await fetch('/api/admin/verification-workflows/validate-stages', {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify(stages)
        });
        return this.handleResponse(res);
    },

    async publishWorkflowVersion(versionId, payload) {
        const res = await fetch(`/api/admin/verification-workflows/versions/${versionId}/publish`, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify(payload || {})
        });
        return this.handleResponse(res);
    },

    async previewWorkflow(companyType, jurisdiction, registrationType) {
        const res = await fetch('/api/admin/verification-workflows/preview', {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify({ companyType, jurisdiction, registrationType })
        });
        return this.handleResponse(res);
    }
};

window.WorkflowConfigApi = WorkflowConfigApi;
