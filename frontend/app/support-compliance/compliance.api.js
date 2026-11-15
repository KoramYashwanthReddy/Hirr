/**
 * HirrApp — Regulatory Compliance Verification & Evidence API Client (Module 126)
 */
const ComplianceApi = {
    baseUrl: '/api/v1/support/compliance',

    async getCatalog() {
        const res = await fetch(`${this.baseUrl}/catalog`);
        const json = await res.json();
        return json.data;
    },

    async getSummary() {
        const res = await fetch(`${this.baseUrl}/summary`);
        const json = await res.json();
        return json.data;
    },

    async getFrameworks(applicableOnly = false) {
        const params = new URLSearchParams();
        if (applicableOnly) params.append('applicableOnly', 'true');
        const res = await fetch(`${this.baseUrl}/frameworks?${params.toString()}`);
        const json = await res.json();
        return json.data;
    },

    async getRequirements(frameworkId = '') {
        const params = new URLSearchParams();
        if (frameworkId) params.append('frameworkId', frameworkId);
        const res = await fetch(`${this.baseUrl}/requirements?${params.toString()}`);
        const json = await res.json();
        return json.data;
    },

    async getControls() {
        const res = await fetch(`${this.baseUrl}/controls`);
        const json = await res.json();
        return json.data;
    },

    async getControlMappings() {
        const res = await fetch(`${this.baseUrl}/control-mappings`);
        const json = await res.json();
        return json.data;
    },

    async runAssessment(payload = {}) {
        const res = await fetch(`${this.baseUrl}/assessments/run`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to execute compliance assessment');
        return json.data;
    },

    async getAssessments() {
        const res = await fetch(`${this.baseUrl}/assessments`);
        const json = await res.json();
        return json.data;
    },

    async getVerificationResults(assessmentId) {
        const res = await fetch(`${this.baseUrl}/assessments/${encodeURIComponent(assessmentId)}/results`);
        const json = await res.json();
        return json.data;
    },

    async getEvidence(controlId = '') {
        const params = new URLSearchParams();
        if (controlId) params.append('controlId', controlId);
        const res = await fetch(`${this.baseUrl}/evidence?${params.toString()}`);
        const json = await res.json();
        return json.data;
    },

    async getGaps(status = '', severity = '') {
        const params = new URLSearchParams();
        if (status) params.append('status', status);
        if (severity) params.append('severity', severity);
        const res = await fetch(`${this.baseUrl}/gaps?${params.toString()}`);
        const json = await res.json();
        return json.data;
    },

    async getExceptions(activeOnly = false) {
        const params = new URLSearchParams();
        if (activeOnly) params.append('activeOnly', 'true');
        const res = await fetch(`${this.baseUrl}/exceptions?${params.toString()}`);
        const json = await res.json();
        return json.data;
    },

    async createException(payload) {
        const res = await fetch(`${this.baseUrl}/exceptions`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to approve compliance exception');
        return json.data;
    },

    async getReport(frameworkId = '', format = 'JSON') {
        const params = new URLSearchParams();
        if (frameworkId) params.append('frameworkId', frameworkId);
        params.append('format', format);
        const res = await fetch(`${this.baseUrl}/report?${params.toString()}`);
        const json = await res.json();
        return json.data;
    }
};

if (typeof module !== 'undefined' && module.exports) {
    module.exports = { ComplianceApi };
}

