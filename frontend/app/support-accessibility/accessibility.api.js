/**
 * =============================================================================
 * HirrApp — Enterprise Accessibility Compliance & Inclusive UX Verification API Client
 * Module 131 (WCAG 2.2 Level AA)
 * =============================================================================
 */
const AccessibilityApi = {
    baseUrl: '/api/v1/support/accessibility',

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

    async listRules() {
        const res = await fetch(`${this.baseUrl}/rules`);
        const json = await res.json();
        return json.data;
    },

    async getRuleById(ruleId) {
        const res = await fetch(`${this.baseUrl}/rules/${encodeURIComponent(ruleId)}`);
        const json = await res.json();
        return json.data;
    },

    async listEvaluations() {
        const res = await fetch(`${this.baseUrl}/evaluations`);
        const json = await res.json();
        return json.data;
    },

    async getEvaluationById(evaluationId) {
        const res = await fetch(`${this.baseUrl}/evaluations/${encodeURIComponent(evaluationId)}`);
        const json = await res.json();
        return json.data;
    },

    async runScan(payload) {
        const res = await fetch(`${this.baseUrl}/evaluations/scan`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Accessibility scan failed');
        return json.data;
    },

    async listIssues(status = '', severity = '', wcagCriterion = '') {
        const params = new URLSearchParams();
        if (status) params.append('status', status);
        if (severity) params.append('severity', severity);
        if (wcagCriterion) params.append('wcagCriterion', wcagCriterion);
        const qs = params.toString() ? `?${params.toString()}` : '';

        const res = await fetch(`${this.baseUrl}/issues${qs}`);
        const json = await res.json();
        return json.data;
    },

    async getIssueById(issueId) {
        const res = await fetch(`${this.baseUrl}/issues/${encodeURIComponent(issueId)}`);
        const json = await res.json();
        return json.data;
    },

    async createIssue(payload) {
        const res = await fetch(`${this.baseUrl}/issues`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to create accessibility issue');
        return json.data;
    },

    async remediateIssue(issueId, payload) {
        const res = await fetch(`${this.baseUrl}/issues/${encodeURIComponent(issueId)}/remediate`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to remediate accessibility issue');
        return json.data;
    },

    async verifyIssue(issueId, payload = {}) {
        const res = await fetch(`${this.baseUrl}/issues/${encodeURIComponent(issueId)}/verify`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to verify accessibility issue');
        return json.data;
    },

    async getUserPreference(username) {
        const res = await fetch(`${this.baseUrl}/preferences/${encodeURIComponent(username)}`);
        const json = await res.json();
        return json.data;
    },

    async saveUserPreference(payload) {
        const res = await fetch(`${this.baseUrl}/preferences`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to save accessibility preferences');
        return json.data;
    },

    async getAuditLedger() {
        const res = await fetch(`${this.baseUrl}/audit-ledger`);
        const json = await res.json();
        return json.data;
    }
};

if (typeof module !== 'undefined' && module.exports) {
    module.exports = AccessibilityApi;
}

