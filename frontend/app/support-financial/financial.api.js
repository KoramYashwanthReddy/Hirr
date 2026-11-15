/**
 * HirrApp — Financial Transaction Integrity, Idempotency & Reconciliation API Client (Module 128)
 */
const FinancialApi = {
    baseUrl: '/api/v1/support/financial',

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

    async listTransactions(filters = {}) {
        const params = new URLSearchParams();
        if (filters.status) params.append('status', filters.status);
        if (filters.provider) params.append('provider', filters.provider);
        if (filters.companyId) params.append('companyId', filters.companyId);
        const res = await fetch(`${this.baseUrl}/transactions?${params.toString()}`);
        const json = await res.json();
        return json.data;
    },

    async getTransaction(ref) {
        const res = await fetch(`${this.baseUrl}/transactions/${encodeURIComponent(ref)}`);
        const json = await res.json();
        return json.data;
    },

    async initiatePayment(payload) {
        const res = await fetch(`${this.baseUrl}/transactions/initiate`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async updateStatus(ref, payload) {
        const res = await fetch(`${this.baseUrl}/transactions/${encodeURIComponent(ref)}/status`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async processWebhook(payload) {
        const res = await fetch(`${this.baseUrl}/webhooks/process`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async requestRefund(ref, payload) {
        const res = await fetch(`${this.baseUrl}/transactions/${encodeURIComponent(ref)}/refunds/request`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async approveRefund(ref, refundRef, payload = {}) {
        const res = await fetch(`${this.baseUrl}/transactions/${encodeURIComponent(ref)}/refunds/${encodeURIComponent(refundRef)}/approve`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async getRefunds(ref) {
        const res = await fetch(`${this.baseUrl}/transactions/${encodeURIComponent(ref)}/refunds`);
        const json = await res.json();
        return json.data;
    },

    async createAdjustment(ref, payload) {
        const res = await fetch(`${this.baseUrl}/transactions/${encodeURIComponent(ref)}/adjustments`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async getAdjustments(ref) {
        const res = await fetch(`${this.baseUrl}/transactions/${encodeURIComponent(ref)}/adjustments`);
        const json = await res.json();
        return json.data;
    },

    async triggerReconciliation(payload = {}) {
        const res = await fetch(`${this.baseUrl}/reconciliation/runs`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async getReconciliationRuns() {
        const res = await fetch(`${this.baseUrl}/reconciliation/runs`);
        const json = await res.json();
        return json.data;
    },

    async getReconciliationRecords(runRef, outcome = null) {
        let url = `${this.baseUrl}/reconciliation/runs/${encodeURIComponent(runRef)}/records`;
        if (outcome) {
            url += `?outcome=${encodeURIComponent(outcome)}`;
        }
        const res = await fetch(url);
        const json = await res.json();
        return json.data;
    },

    async resolveDiscrepancy(recordId, payload) {
        const res = await fetch(`${this.baseUrl}/reconciliation/records/${encodeURIComponent(recordId)}/resolve`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async getAuditLedger(ref) {
        const res = await fetch(`${this.baseUrl}/transactions/${encodeURIComponent(ref)}/audit-ledger`);
        const json = await res.json();
        return json.data;
    },

    async getReconciliationReport(runRef) {
        const res = await fetch(`${this.baseUrl}/reconciliation/runs/${encodeURIComponent(runRef)}/report`);
        const json = await res.json();
        return json.data;
    }
};

if (typeof module !== 'undefined' && module.exports) {
    module.exports = { FinancialApi };
}

