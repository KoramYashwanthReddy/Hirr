/**
 * Super Admin Referral Dispute Resolution & Authorized Credit Adjustment API Client (Module 87).
 * Interacts with /api/v1/superadmin/referrals/disputes.
 */
(function (global) {
    'use strict';

    const BASE_URL = '/api/v1/superadmin/referrals/disputes';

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
                throw new Error('Access denied. Super Admin or Referral Dispute Investigate privileges required.');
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

    const ReferralDisputesApi = {
        /**
         * Fetch platform dispute metrics
         */
        async getMetrics() {
            return request('/metrics');
        },

        /**
         * Search disputes queue with filters and pagination
         */
        async searchQueue(params = {}) {
            const queryParams = new URLSearchParams();
            if (params.page !== undefined) queryParams.append('page', params.page);
            if (params.size !== undefined) queryParams.append('size', params.size);
            if (params.status) queryParams.append('status', params.status);
            if (params.category) queryParams.append('category', params.category);
            if (params.companyId) queryParams.append('companyId', params.companyId);
            if (params.assignedToUserId) queryParams.append('assignedToUserId', params.assignedToUserId);
            if (params.query) queryParams.append('query', params.query);
            if (params.startDate) queryParams.append('startDate', params.startDate);
            if (params.endDate) queryParams.append('endDate', params.endDate);

            const queryString = queryParams.toString();
            return request(`/queue${queryString ? '?' + queryString : ''}`);
        },

        /**
         * Get full dispute detail (timeline, messages, adjustments)
         */
        async getDisputeDetail(disputeReference) {
            return request(`/${encodeURIComponent(disputeReference)}`);
        },

        /**
         * Get authoritative evidence dossier
         */
        async getEvidenceDossier(disputeReference) {
            return request(`/${encodeURIComponent(disputeReference)}/evidence`);
        },

        /**
         * Assign an investigator to a dispute
         */
        async assignInvestigator(disputeReference, payload) {
            return request(`/${encodeURIComponent(disputeReference)}/assign`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Update dispute status
         */
        async updateStatus(disputeReference, payload) {
            return request(`/${encodeURIComponent(disputeReference)}/status`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Request additional information
         */
        async requestInformation(disputeReference, payload) {
            return request(`/${encodeURIComponent(disputeReference)}/request-information`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Escalate dispute
         */
        async escalateDispute(disputeReference, notes) {
            const query = notes ? `?notes=${encodeURIComponent(notes)}` : '';
            return request(`/${encodeURIComponent(disputeReference)}/escalate${query}`, {
                method: 'POST'
            });
        },

        /**
         * Resolve dispute
         */
        async resolveDispute(disputeReference, payload) {
            return request(`/${encodeURIComponent(disputeReference)}/resolve`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Reject dispute
         */
        async rejectDispute(disputeReference, rationale) {
            return request(`/${encodeURIComponent(disputeReference)}/reject?rationale=${encodeURIComponent(rationale)}`, {
                method: 'POST'
            });
        },

        /**
         * Reopen dispute
         */
        async reopenDispute(disputeReference, payload) {
            return request(`/${encodeURIComponent(disputeReference)}/reopen`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Close dispute
         */
        async closeDispute(disputeReference, notes) {
            const query = notes ? `?notes=${encodeURIComponent(notes)}` : '';
            return request(`/${encodeURIComponent(disputeReference)}/close${query}`, {
                method: 'POST'
            });
        },

        /**
         * Request a credit adjustment
         */
        async requestCreditAdjustment(disputeReference, payload) {
            return request(`/${encodeURIComponent(disputeReference)}/adjustments`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * List adjustments for a dispute
         */
        async getDisputeAdjustments(disputeReference) {
            return request(`/${encodeURIComponent(disputeReference)}/adjustments`);
        },

        /**
         * Authorize an adjustment
         */
        async authorizeAdjustment(adjustmentReference, payload = {}) {
            return request(`/adjustments/${encodeURIComponent(adjustmentReference)}/authorize`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Execute an authorized credit adjustment on the immutable ledger
         */
        async executeAdjustment(adjustmentReference, payload = {}) {
            return request(`/adjustments/${encodeURIComponent(adjustmentReference)}/execute`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Cancel an adjustment
         */
        async cancelAdjustment(adjustmentReference, cancellationReason) {
            const query = cancellationReason ? `?cancellationReason=${encodeURIComponent(cancellationReason)}` : '';
            return request(`/adjustments/${encodeURIComponent(adjustmentReference)}/cancel${query}`, {
                method: 'POST'
            });
        }
    };

    global.ReferralDisputesApi = ReferralDisputesApi;
})(window);

