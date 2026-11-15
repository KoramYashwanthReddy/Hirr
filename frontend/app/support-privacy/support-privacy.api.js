/**
 * HirrApp Module 102: Privacy Requests, Data Retention, Redaction & Secure Deletion
 * API Client
 */
const BASE_URL = '/api/v1/support/privacy';

export const SupportPrivacyApi = {

    async fetchJson(endpoint, params = {}, options = {}) {
        const query = new URLSearchParams();
        Object.entries(params).forEach(([key, val]) => {
            if (val !== undefined && val !== null && val !== '') {
                if (Array.isArray(val)) {
                    val.forEach(item => query.append(key, item));
                } else {
                    query.append(key, val);
                }
            }
        });
        const url = `${BASE_URL}${endpoint}${query.toString() ? '?' + query.toString() : ''}`;
        const response = await fetch(url, {
            ...options,
            headers: {
                'Accept': 'application/json',
                'Content-Type': 'application/json',
                'X-Requested-With': 'XMLHttpRequest',
                ...(options.headers || {})
            }
        });
        if (!response.ok) {
            const err = await response.text();
            throw new Error(`Privacy API Error [${response.status}]: ${err || response.statusText}`);
        }
        return await response.json();
    },

    // Privacy Requests
    async createPrivacyRequest(data) {
        return this.fetchJson('/requests', {}, {
            method: 'POST',
            body: JSON.stringify(data)
        });
    },

    async listPrivacyRequests(params = {}) {
        return this.fetchJson('/requests', params);
    },

    async getPrivacyRequest(requestId) {
        return this.fetchJson(`/requests/${encodeURIComponent(requestId)}`);
    },

    async verifyIdentity(requestId, tokenData) {
        return this.fetchJson(`/requests/${encodeURIComponent(requestId)}/verify-identity`, {}, {
            method: 'POST',
            body: JSON.stringify(tokenData)
        });
    },

    async reviewPrivacyRequest(requestId, reviewData) {
        return this.fetchJson(`/requests/${encodeURIComponent(requestId)}/review`, {}, {
            method: 'POST',
            body: JSON.stringify(reviewData)
        });
    },

    async processPrivacyRequest(requestId, processData = {}) {
        return this.fetchJson(`/requests/${encodeURIComponent(requestId)}/process`, {}, {
            method: 'POST',
            body: JSON.stringify(processData)
        });
    },

    // Data Discovery
    async discoverPersonalData(subjectIdentifier, companyScope = '') {
        return this.fetchJson('/discovery', { subjectIdentifier, companyScope });
    },

    // Retention Policies & Dry Run Evaluation
    async listRetentionPolicies(params = {}) {
        return this.fetchJson('/policies', params);
    },

    async createOrUpdatePolicy(policyData) {
        return this.fetchJson('/policies', {}, {
            method: 'POST',
            body: JSON.stringify(policyData)
        });
    },

    async evaluateRetentionPolicy(policyId) {
        return this.fetchJson(`/policies/${encodeURIComponent(policyId)}/evaluate`, {}, {
            method: 'POST'
        });
    },

    async executeRetentionPolicy(policyId, options = {}) {
        return this.fetchJson(`/policies/${encodeURIComponent(policyId)}/execute`, {}, {
            method: 'POST',
            body: JSON.stringify(options)
        });
    },

    // Legal Holds
    async listLegalHolds(params = {}) {
        return this.fetchJson('/holds', params);
    },

    async createLegalHold(holdData) {
        return this.fetchJson('/holds', {}, {
            method: 'POST',
            body: JSON.stringify(holdData)
        });
    },

    async releaseLegalHold(holdId, releaseData) {
        return this.fetchJson(`/holds/${encodeURIComponent(holdId)}/release`, {}, {
            method: 'POST',
            body: JSON.stringify(releaseData)
        });
    },

    // Privacy Audit Trail
    async listAuditEvents(params = {}) {
        return this.fetchJson('/events', params);
    },

    // Privacy Catalog
    async getPrivacyCatalog() {
        return this.fetchJson('/catalog');
    }
};

