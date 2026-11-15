/**
 * =============================================================================
 * HirrApp — Enterprise Service-Level Objectives & Alerting API Client
 * Module 132 (Google SRE Multi-Window Multi-Burn-Rate Model)
 * =============================================================================
 */
const SloApi = {
    baseUrl: '/api/v1/support/slo',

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

    async listSlis(workflow = '', measurementType = '') {
        const params = new URLSearchParams();
        if (workflow) params.append('workflow', workflow);
        if (measurementType) params.append('measurementType', measurementType);
        const qs = params.toString() ? `?${params.toString()}` : '';

        const res = await fetch(`${this.baseUrl}/slis${qs}`);
        const json = await res.json();
        return json.data;
    },

    async getSliById(sliId) {
        const res = await fetch(`${this.baseUrl}/slis/${encodeURIComponent(sliId)}`);
        const json = await res.json();
        return json.data;
    },

    async createSli(payload) {
        const res = await fetch(`${this.baseUrl}/slis`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to create SLI');
        return json.data;
    },

    async listSlos(approvalStatus = '', criticality = '', status = '') {
        const params = new URLSearchParams();
        if (approvalStatus) params.append('approvalStatus', approvalStatus);
        if (criticality) params.append('criticality', criticality);
        if (status) params.append('status', status);
        const qs = params.toString() ? `?${params.toString()}` : '';

        const res = await fetch(`${this.baseUrl}/slos${qs}`);
        const json = await res.json();
        return json.data;
    },

    async getSloById(sloId) {
        const res = await fetch(`${this.baseUrl}/slos/${encodeURIComponent(sloId)}`);
        const json = await res.json();
        return json.data;
    },

    async createSlo(payload) {
        const res = await fetch(`${this.baseUrl}/slos`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to create SLO');
        return json.data;
    },

    async approveSlo(sloId, payload) {
        const res = await fetch(`${this.baseUrl}/slos/${encodeURIComponent(sloId)}/approve`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to update SLO approval');
        return json.data;
    },

    async listEvaluations(sloId = '', reliabilityState = '') {
        const params = new URLSearchParams();
        if (sloId) params.append('sloId', sloId);
        if (reliabilityState) params.append('reliabilityState', reliabilityState);
        const qs = params.toString() ? `?${params.toString()}` : '';

        const res = await fetch(`${this.baseUrl}/evaluations${qs}`);
        const json = await res.json();
        return json.data;
    },

    async evaluateSlo(payload) {
        const res = await fetch(`${this.baseUrl}/evaluations/evaluate`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to evaluate SLO');
        return json.data;
    },

    async listAlertRules(sloId = '', severity = '') {
        const params = new URLSearchParams();
        if (sloId) params.append('sloId', sloId);
        if (severity) params.append('severity', severity);
        const qs = params.toString() ? `?${params.toString()}` : '';

        const res = await fetch(`${this.baseUrl}/alert-rules${qs}`);
        const json = await res.json();
        return json.data;
    },

    async listAlerts(state = '', severity = '', sloId = '') {
        const params = new URLSearchParams();
        if (state) params.append('state', state);
        if (severity) params.append('severity', severity);
        if (sloId) params.append('sloId', sloId);
        const qs = params.toString() ? `?${params.toString()}` : '';

        const res = await fetch(`${this.baseUrl}/alerts${qs}`);
        const json = await res.json();
        return json.data;
    },

    async getAlertById(alertId) {
        const res = await fetch(`${this.baseUrl}/alerts/${encodeURIComponent(alertId)}`);
        const json = await res.json();
        return json.data;
    },

    async acknowledgeAlert(alertId, payload = {}) {
        const res = await fetch(`${this.baseUrl}/alerts/${encodeURIComponent(alertId)}/acknowledge`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to acknowledge alert');
        return json.data;
    },

    async resolveAlert(alertId, payload = {}) {
        const res = await fetch(`${this.baseUrl}/alerts/${encodeURIComponent(alertId)}/resolve`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to resolve alert');
        return json.data;
    },

    async getAuditLedger() {
        const res = await fetch(`${this.baseUrl}/audit-ledger`);
        const json = await res.json();
        return json.data;
    }
};

if (typeof module !== 'undefined' && module.exports) {
    module.exports = SloApi;
}

