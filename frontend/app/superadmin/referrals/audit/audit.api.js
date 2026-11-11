/**
 * Super Admin Referral Audit Explorer & Compliance Reporting API Client (Module 88).
 * Interacts with /api/v1/superadmin/referrals/audit.
 */
(function (global) {
    'use strict';

    const BASE_URL = '/api/v1/superadmin/referrals/audit';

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
                throw new Error('Access denied. Super Admin or Referral Audit Explorer privileges required.');
            }

            if (options.responseType === 'blob') {
                if (!response.ok) {
                    throw new Error(`Export download failed with status ${response.status}`);
                }
                const blob = await response.blob();
                const disposition = response.headers.get('Content-Disposition') || '';
                let filename = 'compliance-audit-export.csv';
                const match = disposition.match(/filename="?([^";]+)"?/i);
                if (match && match[1]) {
                    filename = match[1];
                }
                return { blob, filename };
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

    const ReferralAuditApi = {
        /**
         * Get high-level audit overview and integrity guarantees
         */
        async getOverview(companyId, fromDate, toDate) {
            const params = new URLSearchParams();
            if (companyId) params.append('companyId', companyId);
            if (fromDate) params.append('fromDate', fromDate);
            if (toDate) params.append('toDate', toDate);
            const query = params.toString() ? `?${params.toString()}` : '';
            const res = await request(`/overview${query}`);
            return res.data;
        },

        /**
         * Search audit events with filters and pagination
         */
        async searchEvents(filters = {}, page = 0, size = 20) {
            const params = new URLSearchParams();
            params.append('page', page);
            params.append('size', size);

            if (filters.fromDate) params.append('fromDate', filters.fromDate);
            if (filters.toDate) params.append('toDate', filters.toDate);
            if (filters.category) params.append('category', filters.category);
            if (filters.eventType) params.append('eventType', filters.eventType);
            if (filters.actorUserId) params.append('actorUserId', filters.actorUserId);
            if (filters.actorQuery) params.append('actorQuery', filters.actorQuery);
            if (filters.companyId) params.append('companyId', filters.companyId);
            if (filters.referralId) params.append('referralId', filters.referralId);
            if (filters.rewardId) params.append('rewardId', filters.rewardId);
            if (filters.ledgerTransactionReference) params.append('ledgerTransactionReference', filters.ledgerTransactionReference);
            if (filters.disputeId) params.append('disputeId', filters.disputeId);
            if (filters.correlationId) params.append('correlationId', filters.correlationId);
            if (filters.outcome) params.append('outcome', filters.outcome);
            if (filters.privilegedActionOnly) params.append('privilegedActionOnly', 'true');

            const res = await request(`/events?${params.toString()}`);
            return res.data;
        },

        /**
         * Get detailed audit event by UUID
         */
        async getEventDetail(eventUuid) {
            const res = await request(`/events/${encodeURIComponent(eventUuid)}`);
            return res.data;
        },

        /**
         * Get chronological lifecycle timeline for target
         */
        async getLifecycleTimeline(targetType, targetReference) {
            const res = await request(`/timeline/${encodeURIComponent(targetType)}/${encodeURIComponent(targetReference)}`);
            return res.data;
        },

        /**
         * Get privileged access & governance history
         */
        async getPrivilegedAccess(filters = {}, page = 0, size = 20) {
            const params = new URLSearchParams();
            params.append('page', page);
            params.append('size', size);

            if (filters.fromDate) params.append('fromDate', filters.fromDate);
            if (filters.toDate) params.append('toDate', filters.toDate);
            if (filters.actorUserId) params.append('actorUserId', filters.actorUserId);
            if (filters.actorQuery) params.append('actorQuery', filters.actorQuery);
            if (filters.companyId) params.append('companyId', filters.companyId);
            if (filters.outcome) params.append('outcome', filters.outcome);

            const res = await request(`/privileged-access?${params.toString()}`);
            return res.data;
        },

        /**
         * Generate a bounded compliance audit report
         */
        async generateReport(payload) {
            const res = await request('/reports/generate', {
                method: 'POST',
                body: JSON.stringify(payload)
            });
            return res.data;
        },

        /**
         * Download generated compliance report file (CSV or JSON)
         */
        async downloadReport(reportReference) {
            return await request(`/reports/${encodeURIComponent(reportReference)}/download`, {
                responseType: 'blob'
            });
        },

        /**
         * Get history of previously generated reports
         */
        async getReportHistory(companyId, page = 0, size = 20) {
            const params = new URLSearchParams();
            params.append('page', page);
            params.append('size', size);
            if (companyId) params.append('companyId', companyId);

            const res = await request(`/reports/history?${params.toString()}`);
            return res.data;
        }
    };

    global.ReferralAuditApi = ReferralAuditApi;

})(typeof window !== 'undefined' ? window : this);

