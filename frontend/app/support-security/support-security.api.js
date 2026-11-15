/**
 * HirrApp Module 101: End-to-End Support Security Audit & Authorization Hardening
 * API Client
 */
const BASE_URL = '/api/v1/support/security';

export const SupportSecurityApi = {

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
            throw new Error(`Security API Error [${response.status}]: ${err || response.statusText}`);
        }
        return await response.json();
    },

    async getSecurityPosture() {
        return this.fetchJson('/posture');
    },

    async listFindings(params = {}) {
        return this.fetchJson('/findings', params);
    },

    async getFinding(findingId) {
        return this.fetchJson(`/findings/${encodeURIComponent(findingId)}`);
    },

    async verifyFinding(findingId, verificationData) {
        return this.fetchJson(`/findings/${encodeURIComponent(findingId)}/verify`, {}, {
            method: 'POST',
            body: JSON.stringify(verificationData)
        });
    },

    async listAuditEvents(params = {}) {
        return this.fetchJson('/events', params);
    },

    async evaluateAccess(accessRequest) {
        return this.fetchJson('/evaluate-access', {}, {
            method: 'POST',
            body: JSON.stringify(accessRequest)
        });
    },

    async getSecurityCatalog() {
        return this.fetchJson('/catalog');
    }
};

