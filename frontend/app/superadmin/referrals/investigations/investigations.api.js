/**
 * Super Admin Referral Fraud Investigation API Client (Module 83).
 * Interacts with /api/v1/superadmin/referrals/investigations.
 * Securely transmits JWT bearer tokens and standardizes response payloads.
 */
(function (global) {
    'use strict';

    const BASE_URL = '/api/v1/superadmin/referrals/investigations';

    function getAuthToken() {
        return localStorage.getItem('hyrr_access_token') ||
               localStorage.getItem('auth_token') ||
               localStorage.getItem('token') ||
               localStorage.getItem('hyrr_token') || '';
    }

    async function request(endpoint, options = {}) {
        const token = getAuthToken();
        if (!token) {
            window.location.replace('/auth/login/');
            throw new Error('Authentication required');
        }

        const headers = {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${token}`,
            ...(options.headers || {})
        };

        const config = {
            ...options,
            headers
        };

        try {
            const response = await fetch(`${BASE_URL}${endpoint}`, config);

            if (response.status === 401) {
                localStorage.removeItem('hyrr_access_token');
                window.location.replace('/auth/login/');
                throw new Error('Session expired. Please log in again.');
            }

            if (response.status === 403) {
                throw new Error('Access denied. Super Admin privileges required.');
            }

            const data = await response.json();

            if (!response.ok) {
                const message = data.message || `Request failed with status ${response.status}`;
                throw new Error(message);
            }

            return data;
        } catch (err) {
            console.error(`API Error on [${options.method || 'GET'} ${endpoint}]:`, err);
            throw err;
        }
    }

    const ReferralInvestigationsApi = {
        /**
         * Fetch platform-wide investigation metrics
         */
        async getMetrics() {
            return request('/metrics');
        },

        /**
         * Search cases with filtering and pagination
         */
        async searchCases(params = {}) {
            const queryParams = new URLSearchParams();
            if (params.page !== undefined) queryParams.append('page', params.page);
            if (params.size !== undefined) queryParams.append('size', params.size);
            if (params.status) queryParams.append('status', params.status);
            if (params.priority) queryParams.append('priority', params.priority);
            if (params.riskCategory) queryParams.append('riskCategory', params.riskCategory);
            if (params.query) queryParams.append('query', params.query);
            if (params.companyId) queryParams.append('companyId', params.companyId);

            const queryString = queryParams.toString();
            return request(`/cases${queryString ? '?' + queryString : ''}`);
        },

        /**
         * Get full case detail (alerts, notes, decisions, enforcement actions)
         */
        async getCaseDetail(caseReference) {
            return request(`/cases/${encodeURIComponent(caseReference)}`);
        },

        /**
         * Get full evidence dossier for a case
         */
        async getCaseEvidence(caseReference) {
            return request(`/cases/${encodeURIComponent(caseReference)}/evidence`);
        },

        /**
         * Manually create an investigation case
         */
        async createCase(payload) {
            return request('/cases', {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Trigger deterministic platform risk detection sweep
         */
        async triggerRiskSweep() {
            return request('/cases/detect-risks', {
                method: 'POST'
            });
        },

        /**
         * Assign case to reviewer
         */
        async assignCase(caseReference, payload) {
            return request(`/cases/${encodeURIComponent(caseReference)}/assign`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Update case status with transition audit rationale
         */
        async updateCaseStatus(caseReference, payload) {
            return request(`/cases/${encodeURIComponent(caseReference)}/status`, {
                method: 'PATCH',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Add an investigation note
         */
        async addCaseNote(caseReference, payload) {
            return request(`/cases/${encodeURIComponent(caseReference)}/notes`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Record formal resolution decision
         */
        async recordCaseDecision(caseReference, payload) {
            return request(`/cases/${encodeURIComponent(caseReference)}/decisions`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        }
    };

    global.ReferralInvestigationsApi = ReferralInvestigationsApi;

})(typeof window !== 'undefined' ? window : this);

